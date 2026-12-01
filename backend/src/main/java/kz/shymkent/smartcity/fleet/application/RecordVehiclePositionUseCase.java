package kz.shymkent.smartcity.fleet.application;

import kz.shymkent.smartcity.fleet.domain.VehiclePosition;
import kz.shymkent.smartcity.fleet.infrastructure.VehiclePositionRepository;
import kz.shymkent.smartcity.fleet.infrastructure.VehicleRepository;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.shared.geo.GeoPoints;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/** The real-world integration point for mini-project #8: a GPS tracker/mobile app would
 *  call this (via {@code FleetController}) for every ping. {@code DemoTelemetrySimulator}
 *  is a stand-in caller for the same use case when no real hardware is attached. */
@Service
public class RecordVehiclePositionUseCase {

    private final VehicleRepository vehicleRepository;
    private final VehiclePositionRepository vehiclePositionRepository;

    public RecordVehiclePositionUseCase(VehicleRepository vehicleRepository, VehiclePositionRepository vehiclePositionRepository) {
        this.vehicleRepository = vehicleRepository;
        this.vehiclePositionRepository = vehiclePositionRepository;
    }

    @Transactional
    public void record(UUID vehicleId, double latitude, double longitude, BigDecimal speedKmh, Short headingDegrees) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new ResourceNotFoundException("Vehicle not found.");
        }
        vehiclePositionRepository.save(new VehiclePosition(vehicleId, GeoPoints.of(latitude, longitude), speedKmh, headingDegrees));
    }
}
