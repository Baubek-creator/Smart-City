package kz.shymkent.smartcity.fleet.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Maps to {@code fleet.vehicle_positions} -- the raw telemetry log. Every insert here
 *  fires the trigger that refreshes {@link Vehicle}'s denormalized {@code last*} fields. */
@Entity
@Table(name = "vehicle_positions", schema = "fleet")
public class VehiclePosition {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(nullable = false, columnDefinition = "geography(Point,4326)")
    private Point position;

    @Column(name = "speed_kmh")
    private BigDecimal speedKmh;

    @Column(name = "heading_degrees")
    private Short headingDegrees;

    @CreationTimestamp
    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    protected VehiclePosition() {
    }

    public VehiclePosition(UUID vehicleId, Point position, BigDecimal speedKmh, Short headingDegrees) {
        this.vehicleId = vehicleId;
        this.position = position;
        this.speedKmh = speedKmh;
        this.headingDegrees = headingDegrees;
    }

    public UUID getId() { return id; }
    public UUID getVehicleId() { return vehicleId; }
    public Point getPosition() { return position; }
    public BigDecimal getSpeedKmh() { return speedKmh; }
    public Short getHeadingDegrees() { return headingDegrees; }
    public Instant getRecordedAt() { return recordedAt; }
}
