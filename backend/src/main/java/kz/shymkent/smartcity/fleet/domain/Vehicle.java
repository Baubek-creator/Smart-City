package kz.shymkent.smartcity.fleet.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.locationtech.jts.geom.Point;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Maps to {@code fleet.vehicles} (mini-project #8). Every {@code last*} field is
 *  {@code insertable=false, updatable=false} -- entirely owned by the
 *  {@code fleet.update_vehicle_last_position} trigger (see {@code
 *  V8__mini_projects_fleet_opendata_kb.sql}), the same "DB-trigger-owned denormalized
 *  column" pattern as {@code appointment.domain.TimeSlot.bookedCount}. */
@Entity
@Table(name = "vehicles", schema = "fleet")
public class Vehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "plate_number", nullable = false, unique = true)
    private String plateNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    private VehicleType vehicleType;

    @Column(name = "department_id", nullable = false)
    private UUID departmentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VehicleStatus status = VehicleStatus.ACTIVE;

    @Column(name = "last_position", insertable = false, updatable = false, columnDefinition = "geography(Point,4326)")
    private Point lastPosition;

    @Column(name = "last_speed_kmh", insertable = false, updatable = false)
    private BigDecimal lastSpeedKmh;

    @Column(name = "last_heading_degrees", insertable = false, updatable = false)
    private Short lastHeadingDegrees;

    @Column(name = "last_recorded_at", insertable = false, updatable = false)
    private Instant lastRecordedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Vehicle() {
    }

    public UUID getId() { return id; }
    public String getPlateNumber() { return plateNumber; }
    public VehicleType getVehicleType() { return vehicleType; }
    public UUID getDepartmentId() { return departmentId; }
    public VehicleStatus getStatus() { return status; }
    public Point getLastPosition() { return lastPosition; }
    public BigDecimal getLastSpeedKmh() { return lastSpeedKmh; }
    public Short getLastHeadingDegrees() { return lastHeadingDegrees; }
    public Instant getLastRecordedAt() { return lastRecordedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
