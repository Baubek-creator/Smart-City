package kz.shymkent.smartcity.appointment.application;

import kz.shymkent.smartcity.appointment.domain.TimeSlot;
import kz.shymkent.smartcity.appointment.infrastructure.TimeSlotRepository;
import kz.shymkent.smartcity.referencedata.domain.MunicipalService;
import kz.shymkent.smartcity.referencedata.infrastructure.MunicipalServiceRepository;
import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Staff-facing slot generation for mini-project #6 -- one call carves a day (or any
 * window) into back-to-back slots sized to the service's {@code duration_minutes}.
 * All-or-nothing: a single overlap with the staff member's existing schedule (the
 * {@code EXCLUDE USING gist} guard in {@code appt.time_slots}) aborts the whole batch
 * rather than leaving a partially-generated day, since Postgres aborts the rest of the
 * transaction the instant one statement violates a constraint anyway.
 */
@Service
public class GenerateTimeSlotsUseCase {

    private final kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy access;
    private final TimeSlotRepository timeSlotRepository;
    private final MunicipalServiceRepository serviceRepository;

    public GenerateTimeSlotsUseCase(TimeSlotRepository timeSlotRepository, MunicipalServiceRepository serviceRepository, kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy access) {
        this.access = access;
        this.timeSlotRepository = timeSlotRepository;
        this.serviceRepository = serviceRepository;
    }

    @Transactional
    public int generate(UUID serviceId, UUID staffId, Instant windowStart, Instant windowEnd, int capacityPerSlot) {
        MunicipalService service = serviceRepository.lockById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found."));
        access.requireDepartment(service.getDepartmentId());
        if (staffId != null) access.requireActiveAssigneeInDepartment(staffId, service.getDepartmentId());
        if (capacityPerSlot < 1 || capacityPerSlot > 50) throw new ValidationException("Capacity must be 1 to 50.");
        int durationMinutes = service.getDurationMinutes();
        if (durationMinutes <= 0) {
            throw new ValidationException("This service has no configured duration.");
        }
        if (windowEnd == null || windowStart == null || !windowEnd.isAfter(windowStart)) {
            throw new ValidationException("End time must be after start time.");
        }

        if (windowStart.isBefore(Instant.now())) throw new ValidationException("Slots can only be created in the future.");
        var city = java.time.ZoneId.of("Asia/Almaty");
        var from = windowStart.atZone(city);
        var until = windowEnd.atZone(city);
        if (!from.toLocalDate().equals(until.toLocalDate()) || from.getHour() < 8
                || until.toLocalTime().isAfter(java.time.LocalTime.of(20, 0))) {
            throw new ValidationException("Choose one day between 08:00 and 20:00.");
        }
        if (Duration.between(windowStart, windowEnd).toMinutes() / durationMinutes > 1000) {
            throw new ValidationException("Generate at most 1000 time slots per request.");
        }
        if (staffId == null && timeSlotRepository.existsByServiceIdAndStaffIdIsNullAndStartsAtLessThanAndEndsAtGreaterThan(serviceId, windowEnd, windowStart))
            throw new ConflictException("This service already has a schedule in that time window.");
        List<TimeSlot> toCreate = new ArrayList<>();
        Instant cursor = windowStart;
        Duration slotLength = Duration.ofMinutes(durationMinutes);
        while (!cursor.plus(slotLength).isAfter(windowEnd)) {
            toCreate.add(new TimeSlot(serviceId, staffId, cursor, cursor.plus(slotLength), Math.max(1, capacityPerSlot)));
            cursor = cursor.plus(slotLength);
        }
        if (toCreate.isEmpty()) {
            throw new ValidationException("The chosen time window is shorter than this service's duration.");
        }

        try {
            timeSlotRepository.saveAll(toCreate);
            timeSlotRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("One or more of the generated slots overlap with this staff member's "
                    + "existing schedule. No slots were created -- adjust the time window and try again.");
        }
        return toCreate.size();
    }
}
