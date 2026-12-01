package kz.shymkent.smartcity.appointment.application;

import kz.shymkent.smartcity.appointment.domain.Appointment;
import kz.shymkent.smartcity.appointment.infrastructure.AppointmentRepository;
import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CancelAppointmentUseCase {

    private final AppointmentRepository appointmentRepository;

    public CancelAppointmentUseCase(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional
    public void cancel(UUID appointmentId, UUID citizenId) {
        Appointment appointment = appointmentRepository.findForUpdate(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        if (!appointment.getCitizenId().equals(citizenId)) {
            throw new ForbiddenException("You can only cancel your own appointments.");
        }
        appointment.cancel();
        appointmentRepository.save(appointment);
    }
}
