package kz.shymkent.smartcity.fleet.infrastructure;

import kz.shymkent.smartcity.fleet.domain.VehiclePosition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VehiclePositionRepository extends JpaRepository<VehiclePosition, UUID> {
    List<VehiclePosition> findTop50ByVehicleIdOrderByRecordedAtDesc(UUID vehicleId);
}
