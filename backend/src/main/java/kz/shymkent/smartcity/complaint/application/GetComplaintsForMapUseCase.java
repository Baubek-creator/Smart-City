package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.shared.geo.GeoPoints;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Feeds {@code gis.application.GetPublicMapDataUseCase} (mini-project #5) -- the one
 *  narrow read surface {@code gis} depends on instead of reaching into
 *  {@code complaint.infrastructure} directly. Every geolocated complaint is public map
 *  data by design (citizens submitting a complaint are told it becomes visible on the
 *  city map -- see roadmap Phase 7 business rules); nothing citizen-identifying is
 *  included in {@link ComplaintMapPoint}. */
@Service
@Transactional(readOnly = true)
public class GetComplaintsForMapUseCase {

    private final ComplaintRepository complaintRepository;

    public GetComplaintsForMapUseCase(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    private final com.github.benmanes.caffeine.cache.Cache<String, java.util.Map<java.util.UUID, Long>> aggregates =
            com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
                    .expireAfterWrite(java.time.Duration.ofSeconds(30)).maximumSize(1).build();

    public java.util.Map<java.util.UUID, Long> districtCounts() {
        return aggregates.get("districts", ignored -> loadDistrictCounts());
    }

    private java.util.Map<java.util.UUID, Long> loadDistrictCounts() {
        var counts = new java.util.HashMap<java.util.UUID, Long>();
        for (var row : complaintRepository.mappedDistrictCounts()) {
            counts.put(java.util.UUID.fromString(row[0].toString()), ((Number) row[1]).longValue());
        }
        return java.util.Map.copyOf(counts);
    }

    public List<ComplaintMapPoint> staffPoints(boolean cityWide, java.util.UUID department, String status,
                                               java.util.UUID category, java.util.UUID district, List<Double> bounds) {
        return complaintRepository.mapPoints(cityWide, department, status, category, district,
                bounds == null ? null : bounds.get(0), bounds == null ? null : bounds.get(1),
                bounds == null ? null : bounds.get(2), bounds == null ? null : bounds.get(3))
                .stream().map(this::toPoint).toList();
    }

    private ComplaintMapPoint toPoint(Complaint c) {
        return new ComplaintMapPoint(c.getId(), c.getReferenceNumber(), c.getTitle(), c.getStatus(), c.getCategoryId(), c.getDepartmentId(),
                c.getDistrictId(), GeoPoints.latitudeOf(c.getGeolocation()), GeoPoints.longitudeOf(c.getGeolocation()),
                c.getCreatedAt());
    }
}
