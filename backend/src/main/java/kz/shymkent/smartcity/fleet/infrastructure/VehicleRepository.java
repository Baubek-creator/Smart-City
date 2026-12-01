package kz.shymkent.smartcity.fleet.infrastructure;

import kz.shymkent.smartcity.fleet.domain.Vehicle;
import kz.shymkent.smartcity.fleet.domain.VehicleStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {
    List<Vehicle> findAllByOrderByPlateNumberAsc();
    List<Vehicle> findByStatusOrderByPlateNumberAsc(VehicleStatus status);
    long countByStatus(VehicleStatus status);
}
