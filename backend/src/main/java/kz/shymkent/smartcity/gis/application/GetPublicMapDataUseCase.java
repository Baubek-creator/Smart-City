package kz.shymkent.smartcity.gis.application;

import kz.shymkent.smartcity.complaint.application.ComplaintMapPoint;
import kz.shymkent.smartcity.complaint.application.GetComplaintsForMapUseCase;
import kz.shymkent.smartcity.referencedata.domain.District;
import kz.shymkent.smartcity.referencedata.infrastructure.DistrictRepository;
import kz.shymkent.smartcity.shared.geo.GeoJson;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mini-project #5 (GIS Map): assembles one GeoJSON {@code FeatureCollection} combining
 * complaint pins (from {@code complaint.application.GetComplaintsForMapUseCase} -- never
 * {@code complaint.infrastructure} directly) with district boundary polygons (from
 * {@code referencedata}). Filtering is done here, not in SQL, since the realistic data
 * volume for a demo/thesis dataset (hundreds of complaints) makes an in-memory filter
 * simple and fast enough, and keeps {@code GetComplaintsForMapUseCase}'s contract
 * (\"all geolocated complaints\") reusable by other callers unfiltered.
 */
@Service
@Transactional(readOnly = true)
public class GetPublicMapDataUseCase {

    private final GetComplaintsForMapUseCase getComplaintsForMapUseCase;
    private final DistrictRepository districtRepository;

    public GetPublicMapDataUseCase(GetComplaintsForMapUseCase getComplaintsForMapUseCase, DistrictRepository districtRepository) {
        this.getComplaintsForMapUseCase = getComplaintsForMapUseCase;
        this.districtRepository = districtRepository;
    }

    public Map<String, Object> getMapData(String statusFilter, UUID categoryFilter, UUID districtFilter) {
        var counts = getComplaintsForMapUseCase.districtCounts();
        List<Map<String, Object>> features = new java.util.ArrayList<>();

        for (District district : districtRepository.findAllByOrderByNameAsc()) {
            if (district.getBoundary() == null) {
                continue;
            }
            Map<String, Object> properties = new LinkedHashMap<>();
            properties.put("id", district.getId());
            properties.put("code", district.getCode());
            properties.put("name", district.getName());
            properties.put("layer", "districts");
            long count = counts.getOrDefault(district.getId(), 0L);
            // Fixed, coarse buckets; omit sparse cohorts to avoid identifying individuals.
            // This public aggregation deliberately ignores query filters (differencing attacks).
            properties.put("complaintCount", count >= 10 ? (count / 10) * 10 : null);
            features.add(GeoJson.feature(GeoJson.fromMultiPolygon(district.getBoundary()), properties));
        }

        return GeoJson.featureCollection(features);
    }
    /** Exact geolocation is available ONLY to authorized employees of the relevant department. */
    public Map<String,Object> getStaffMapData(String status, UUID categoryId, UUID districtId, List<Double> bounds) {
        var principal = kz.shymkent.smartcity.shared.security.CurrentUser.require();
        boolean cityWide = principal.getRole() == kz.shymkent.smartcity.shared.security.Role.CITY_EXECUTIVE ||
                principal.getRole() == kz.shymkent.smartcity.shared.security.Role.SYSTEM_ADMINISTRATOR;
        var points = getComplaintsForMapUseCase.staffPoints(cityWide, principal.getDepartmentId(), status, categoryId, districtId, bounds);
        @SuppressWarnings("unchecked")
        var features = new java.util.ArrayList<Map<String,Object>>(
                (List<Map<String,Object>>) getMapData(null,null,null).get("features"));
        for (var p : points) {
            var fields = new LinkedHashMap<String,Object>();
            fields.put("id", p.id()); fields.put("referenceNumber",p.referenceNumber());
            fields.put("title", p.title());fields.put("status",p.status());
            fields.put("layer","complaints");
            features.add(GeoJson.feature(GeoJson.fromPoint(
                    kz.shymkent.smartcity.shared.geo.GeoPoints.of(p.latitude(),p.longitude())), fields));
        }
        return GeoJson.featureCollection(features);
    }
}
