package kz.almaty.smartcity.fleet.infrastructure;

import kz.almaty.smartcity.fleet.domain.VehiclePosition;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VehiclePositionRepository extends JpaRepository<VehiclePosition, UUID> {
    List<VehiclePosition> findTop50ByVehicleIdOrderByRecordedAtDesc(UUID vehicleId);
}
