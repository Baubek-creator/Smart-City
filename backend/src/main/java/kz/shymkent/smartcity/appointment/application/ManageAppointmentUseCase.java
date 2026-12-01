package kz.shymkent.smartcity.appointment.application;

import kz.shymkent.smartcity.appointment.domain.Appointment;
import kz.shymkent.smartcity.appointment.infrastructure.AppointmentRepository;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Staff-side front-desk actions for mini-project #6: check-in, complete, no-show. */
@Service
public class ManageAppointmentUseCase {

    private final AppointmentRepository appointmentRepository;

    private final kz.shymkent.smartcity.appointment.infrastructure.TimeSlotRepository slots;
    private final kz.shymkent.smartcity.referencedata.infrastructure.MunicipalServiceRepository services;
    private final kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy access;

    public void requireSlotAccess(UUID id) {
        var slot = slots.findById(id).orElseThrow(() -> new ResourceNotFoundException("Slot not found."));
        requireServiceAccess(slot.getServiceId());
    }

    public void requireServiceAccess(UUID serviceId) {
        var service = services.findById(serviceId).orElseThrow(() -> new ResourceNotFoundException("Service not found."));
        access.requireDepartment(service.getDepartmentId());
    }

    public ManageAppointmentUseCase(AppointmentRepository appointmentRepository,
            kz.shymkent.smartcity.appointment.infrastructure.TimeSlotRepository slots,
            kz.shymkent.smartcity.referencedata.infrastructure.MunicipalServiceRepository services,
            kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy access) {
        this.slots = slots;
        this.services = services;
        this.access = access;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional
    public void checkIn(UUID appointmentId) {
        Appointment appointment = load(appointmentId);
        appointment.checkIn();
        appointmentRepository.save(appointment);
    }

    @Transactional
    public void complete(UUID appointmentId) {
        Appointment appointment = load(appointmentId);
        appointment.complete();
        appointmentRepository.save(appointment);
    }

    @Transactional
    public void markNoShow(UUID appointmentId) {
        Appointment appointment = load(appointmentId);
        appointment.markNoShow();
        appointmentRepository.save(appointment);
    }

    private Appointment load(UUID id) {
        var appointment = appointmentRepository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Appointment not found."));
        requireSlotAccess(appointment.getTimeSlotId());
        return appointment;
    }
}
