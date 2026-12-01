package kz.almaty.smartcity.appointment.application;

import kz.almaty.smartcity.appointment.domain.Appointment;
import kz.almaty.smartcity.appointment.infrastructure.AppointmentRepository;
import kz.almaty.smartcity.shared.exception.ForbiddenException;
import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CancelAppointmentUseCase {

    private final AppointmentRepository appointmentRepository;
    private final kz.almaty.smartcity.appointment.infrastructure.TimeSlotRepository slots;

    public CancelAppointmentUseCase(AppointmentRepository appointmentRepository,
                                    kz.almaty.smartcity.appointment.infrastructure.TimeSlotRepository slots) {
        this.slots = slots;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional
    public void cancel(UUID appointmentId, UUID citizenId) {
        Appointment appointment = appointmentRepository.findForUpdate(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (!appointment.getCitizenId().equals(citizenId)) {
            throw new ForbiddenException("You can only cancel your own appointments.");
        }
        appointment.cancel(slots.findById(appointment.getTimeSlotId()).orElseThrow().getStartsAt(), java.time.Instant.now());
        appointmentRepository.save(appointment);
    }
}
