package kz.shymkent.smartcity.appointment.application;

import kz.shymkent.smartcity.appointment.domain.Appointment;
import kz.shymkent.smartcity.appointment.infrastructure.AppointmentRepository;
import kz.shymkent.smartcity.appointment.infrastructure.TimeSlotRepository;
import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import kz.shymkent.smartcity.shared.infrastructure.ReferenceCodeGenerator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * BR-APT-02 (max 3 active appointments/citizen) and slot capacity are both enforced by
 * DB triggers (see {@code V3__init_appt_ai_gis.sql}) -- {@code flush()} forces those
 * triggers to run inside this method's try/catch instead of at end-of-transaction, so a
 * violation becomes a clean 409 here rather than falling through to
 * {@code GlobalExceptionHandler}'s generic 500.
 */
@Service
public class BookAppointmentUseCase {

    private final TimeSlotRepository timeSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final ReferenceCodeGenerator referenceCodeGenerator;
    private final org.springframework.context.ApplicationEventPublisher events;

    public BookAppointmentUseCase(TimeSlotRepository timeSlotRepository, AppointmentRepository appointmentRepository,
                                   ReferenceCodeGenerator referenceCodeGenerator,
                                   org.springframework.context.ApplicationEventPublisher events) {
        this.events = events;
        this.timeSlotRepository = timeSlotRepository;
        this.appointmentRepository = appointmentRepository;
        this.referenceCodeGenerator = referenceCodeGenerator;
    }

    @Transactional
    public Appointment book(UUID citizenId, UUID timeSlotId) {
        var slot = timeSlotRepository.findById(timeSlotId)
                .orElseThrow(() -> new ResourceNotFoundException("Time slot not found."));
        if (slot.getStartsAt().isBefore(Instant.now())) {
            throw new ValidationException("This time slot is in the past.");
        }

        String referenceCode = referenceCodeGenerator.next("APT");
        Appointment appointment = new Appointment(citizenId, timeSlotId, referenceCode);
        try {
            appointmentRepository.save(appointment);
            appointmentRepository.flush();
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains("ux_appointments_citizen_slot")) {
                throw new ConflictException("You already have an appointment for this time.");
            }
            throw new ConflictException("This time slot is no longer available, or you already have the "
                    + "maximum of 3 active appointments.");
        }
        events.publishEvent(new AppointmentBookedEvent(citizenId, referenceCode, slot.getStartsAt()));
        return appointment;
    }
}
