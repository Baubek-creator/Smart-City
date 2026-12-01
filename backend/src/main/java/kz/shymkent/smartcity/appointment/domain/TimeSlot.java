package kz.shymkent.smartcity.appointment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code appt.time_slots} (mini-project #6). {@code bookedCount} is
 *  {@code insertable=false, updatable=false}: it is entirely DB-owned (default 0 on
 *  insert, then maintained by the {@code appt.adjust_slot_booked_count} trigger on every
 *  appointment insert/update/delete -- see {@code V3__init_appt_ai_gis.sql}). Hibernate
 *  must never write it, or it could clobber a value the trigger just set behind its back. */
@Entity
@Table(name = "time_slots", schema = "appt")
public class TimeSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "staff_id")
    private UUID staffId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private int capacity = 1;

    @Column(name = "booked_count", insertable = false, updatable = false)
    private int bookedCount;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TimeSlot() {
    }

    public TimeSlot(UUID serviceId, UUID staffId, Instant startsAt, Instant endsAt, int capacity) {
        this.serviceId = serviceId;
        this.staffId = staffId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = capacity;
    }

    public boolean hasCapacity() {
        return bookedCount < capacity;
    }

    public UUID getId() { return id; }
    public UUID getServiceId() { return serviceId; }
    public UUID getStaffId() { return staffId; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public int getCapacity() { return capacity; }
    public int getBookedCount() { return bookedCount; }
    public Instant getCreatedAt() { return createdAt; }
}
