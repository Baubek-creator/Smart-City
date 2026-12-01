package kz.shymkent.smartcity.opendata.application;

import kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats;
import kz.shymkent.smartcity.complaint.application.GetComplaintVolumeStatsUseCase;
import kz.shymkent.smartcity.fleet.domain.Vehicle;
import kz.shymkent.smartcity.fleet.infrastructure.VehicleRepository;
import kz.shymkent.smartcity.opendata.infrastructure.DatasetRepository;
import kz.shymkent.smartcity.referencedata.infrastructure.DistrictRepository;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.shared.geo.GeoJson;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Mini-project #9: the actual data behind each catalog entry, always computed live from
 * the owning module's own read surface -- never a stored snapshot. Cross-module reads
 * (complaint, referencedata, fleet) all go through application-layer use cases or
 * read-mostly repositories, same as everywhere else in this codebase; {@code opendata}
 * itself owns nothing but the catalog metadata.
 */
@Service
@Transactional(readOnly = true)
public class GetDatasetContentUseCase {

    private final DatasetRepository datasetRepository;
    private final GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase;
    private final DistrictRepository districtRepository;
    private final VehicleRepository vehicleRepository;

    public GetDatasetContentUseCase(DatasetRepository datasetRepository, GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase,
                                     DistrictRepository districtRepository, VehicleRepository vehicleRepository) {
        this.datasetRepository = datasetRepository;
        this.getComplaintVolumeStatsUseCase = getComplaintVolumeStatsUseCase;
        this.districtRepository = districtRepository;
        this.vehicleRepository = vehicleRepository;
    }

    public Object content(String slug) {
        datasetRepository.findBySlug(slug).orElseThrow(() -> new ResourceNotFoundException("Unknown dataset: " + slug));

        return switch (slug) {
            case "complaints-by-district" -> getComplaintVolumeStatsUseCase.get().byDistrict().stream()
                    .filter(d -> d.count() >= 10)
                    .map(d -> new kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats.DistrictCount(
                            d.districtId(), d.count() / 10 * 10)).toList();
            case "complaints-by-category" -> getComplaintVolumeStatsUseCase.get().byCategory().stream()
                    .filter(d -> d.count() >= 10)
                    .map(d -> new kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats.CategoryCount(
                            d.categoryId(), d.count() / 10 * 10)).toList();
            case "department-performance" -> getComplaintVolumeStatsUseCase.get().resolutionByDepartment();
            case "city-districts" -> districtsAsGeoJson();
            case "municipal-fleet" -> fleetByType();
            default -> throw new ResourceNotFoundException("Unknown dataset: " + slug);
        };
    }

    private Map<String, Object> districtsAsGeoJson() {
        List<Map<String, Object>> features = districtRepository.findAllByOrderByNameAsc().stream()
                .filter(d -> d.getBoundary() != null)
                .map(d -> {
                    Map<String, Object> properties = new LinkedHashMap<>();
                    properties.put("code", d.getCode());
                    properties.put("name", d.getName());
                    return GeoJson.feature(GeoJson.fromMultiPolygon(d.getBoundary()), properties);
                })
                .collect(Collectors.toList());
        return GeoJson.featureCollection(features);
    }

    private List<Map<String, Object>> fleetByType() {
        Map<String, Long> counts = vehicleRepository.findAllByOrderByPlateNumberAsc().stream()
                .collect(Collectors.groupingBy(v -> v.getVehicleType().name(), Collectors.counting()));
        return counts.entrySet().stream()
                .map(e -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("vehicleType", e.getKey());
                    row.put("count", e.getValue());
                    return row;
                })
                .collect(Collectors.toList());
    }
}
