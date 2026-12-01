package kz.shymkent.smartcity.fleet.application;

import kz.shymkent.smartcity.fleet.domain.Vehicle;
import kz.shymkent.smartcity.fleet.infrastructure.VehicleRepository;
import kz.shymkent.smartcity.shared.geo.GeoPoints;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Mini-project #8's live map feed -- staff-only (see {@code FleetController}); the
 *  public-facing, aggregated view of the fleet lives in mini-project #9's Open Data
 *  catalog instead ({@code opendata.presentation.OpenDataController}). */
@Service
@Transactional(readOnly = true)
public class GetFleetSnapshotUseCase {

    private final VehicleRepository vehicleRepository;

    public GetFleetSnapshotUseCase(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    public List<VehicleSnapshot> all() {
        return vehicleRepository.findAllByOrderByPlateNumberAsc().stream().map(this::toSnapshot).toList();
    }

    private VehicleSnapshot toSnapshot(Vehicle v) {
        Double lat = v.getLastPosition() != null ? GeoPoints.latitudeOf(v.getLastPosition()) : null;
        Double lng = v.getLastPosition() != null ? GeoPoints.longitudeOf(v.getLastPosition()) : null;
        return new VehicleSnapshot(v.getId(), v.getPlateNumber(), v.getVehicleType(), v.getDepartmentId(), v.getStatus(),
                lat, lng, v.getLastSpeedKmh(), v.getLastHeadingDegrees(), v.getLastRecordedAt());
    }
}
