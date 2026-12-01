package kz.shymkent.smartcity.fleet.infrastructure;

import kz.shymkent.smartcity.fleet.domain.Vehicle;
import kz.shymkent.smartcity.fleet.domain.VehiclePosition;
import kz.shymkent.smartcity.fleet.domain.VehicleStatus;
import kz.shymkent.smartcity.shared.geo.GeoPoints;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mini-project #8's live demo engine: every 8s, nudges each active vehicle a small
 * random step within Shymkent's bounding box and records it as real telemetry, so the
 * fleet map actually moves during a defense demo instead of showing static seed data --
 * no GPS hardware or external feed needed. {@code @Profile("dev")} makes this
 * structurally impossible to run against a production database (see
 * {@code docker-compose.override.yml}'s {@code SPRING_PROFILES_ACTIVE=dev}), rather than
 * relying on a comment or a config flag someone could forget to set.
 */
@Component
@Profile("dev")
public class DemoTelemetrySimulator {

    private static final double MIN_LAT = 42.24;
    private static final double MAX_LAT = 42.37;
    private static final double MIN_LNG = 69.45;
    private static final double MAX_LNG = 69.65;
    private static final double STEP_DEGREES = 0.0015;

    private final VehicleRepository vehicleRepository;
    private final VehiclePositionRepository vehiclePositionRepository;
    private final Map<UUID, double[]> lastKnown = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public DemoTelemetrySimulator(VehicleRepository vehicleRepository, VehiclePositionRepository vehiclePositionRepository) {
        this.vehicleRepository = vehicleRepository;
        this.vehiclePositionRepository = vehiclePositionRepository;
    }

    @Scheduled(fixedRate = 8000)
    @Transactional
    public void tick() {
        for (Vehicle vehicle : vehicleRepository.findByStatusOrderByPlateNumberAsc(VehicleStatus.ACTIVE)) {
            double[] point = lastKnown.computeIfAbsent(vehicle.getId(), id -> startingPointFor(vehicle));
            point[0] = clamp(point[0] + (random.nextDouble() - 0.5) * STEP_DEGREES, MIN_LAT, MAX_LAT);
            point[1] = clamp(point[1] + (random.nextDouble() - 0.5) * STEP_DEGREES, MIN_LNG, MAX_LNG);

            BigDecimal speedKmh = BigDecimal.valueOf(10 + random.nextInt(40));
            short heading = (short) random.nextInt(360);
            vehiclePositionRepository.save(new VehiclePosition(vehicle.getId(), GeoPoints.of(point[0], point[1]), speedKmh, heading));
        }
    }

    private double[] startingPointFor(Vehicle vehicle) {
        if (vehicle.getLastPosition() != null) {
            return new double[]{GeoPoints.latitudeOf(vehicle.getLastPosition()), GeoPoints.longitudeOf(vehicle.getLastPosition())};
        }
        return new double[]{
                MIN_LAT + random.nextDouble() * (MAX_LAT - MIN_LAT),
                MIN_LNG + random.nextDouble() * (MAX_LNG - MIN_LNG)
        };
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
