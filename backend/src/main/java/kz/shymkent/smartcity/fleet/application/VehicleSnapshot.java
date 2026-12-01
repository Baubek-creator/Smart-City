package kz.shymkent.smartcity.fleet.application;

import kz.shymkent.smartcity.fleet.domain.VehicleStatus;
import kz.shymkent.smartcity.fleet.domain.VehicleType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record VehicleSnapshot(UUID id, String plateNumber, VehicleType vehicleType, UUID departmentId,
                               VehicleStatus status, Double latitude, Double longitude, BigDecimal speedKmh,
                               Short headingDegrees, Instant lastRecordedAt) {
}
