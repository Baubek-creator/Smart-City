package kz.shymkent.smartcity.appointment.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code appt.appointments}. Concurrency-sensitive invariants (max 3 active per
 *  citizen, no double-booking a slot past capacity) are enforced by DB triggers, not
 *  here -- see {@code BookAppointmentUseCase} for how the resulting
 *  {@code DataIntegrityViolationException} is translated into a clean 409. */
@Entity
@Table(name = "appointments", schema = "appt")
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "citizen_id", nullable = false)
    private UUID citizenId;

    @Column(name = "time_slot_id", nullable = false)
    private UUID timeSlotId;

    @Column(name = "reference_code", nullable = false, unique = true, updatable = false)
    private String referenceCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AppointmentStatus status = AppointmentStatus.BOOKED;

    @CreationTimestamp
    @Column(name = "booked_at", nullable = false, updatable = false)
    private Instant bookedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    protected Appointment() {
    }

    public Appointment(UUID citizenId, UUID timeSlotId, String referenceCode) {
        this.citizenId = citizenId;
        this.timeSlotId = timeSlotId;
        this.referenceCode = referenceCode;
    }

    public void cancel(Instant slotStart, Instant now) {
        requireStatus(AppointmentStatus.BOOKED);
        require(now.isBefore(slotStart), "The appointment has already started.");
        this.status = AppointmentStatus.CANCELLED;
        this.cancelledAt = now;
    }

    public void checkIn(Instant slotStart, Instant slotEnd, Instant now) {
        requireStatus(AppointmentStatus.BOOKED);
        require(!now.isBefore(slotStart.minusSeconds(30 * 60)) && now.isBefore(slotEnd),
                "Check-in opens 30 minutes before the appointment.");
        this.status = AppointmentStatus.CHECKED_IN;
        this.checkedInAt = now;
    }

    public void complete(Instant slotStart, Instant now) {
        requireStatus(AppointmentStatus.CHECKED_IN);
        require(!now.isBefore(slotStart), "The appointment has not started yet.");
        this.status = AppointmentStatus.COMPLETED;
    }

    public void markNoShow(Instant slotStart, Instant now) {
        requireStatus(AppointmentStatus.BOOKED);
        require(!now.isBefore(slotStart.plusSeconds(15 * 60)), "A no-show can be recorded 15 minutes after the start.");
        this.status = AppointmentStatus.NO_SHOW;
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new kz.shymkent.smartcity.shared.exception.ConflictException(message);
    }

    private void requireStatus(AppointmentStatus expected) {
        if (status != expected) throw new kz.shymkent.smartcity.shared.exception.ConflictException("Appointment status has changed.");
    }

    public UUID getId() { return id; }
    public UUID getCitizenId() { return citizenId; }
    public UUID getTimeSlotId() { return timeSlotId; }
    public String getReferenceCode() { return referenceCode; }
    public AppointmentStatus getStatus() { return status; }
    public Instant getBookedAt() { return bookedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Instant getCheckedInAt() { return checkedInAt; }
}
