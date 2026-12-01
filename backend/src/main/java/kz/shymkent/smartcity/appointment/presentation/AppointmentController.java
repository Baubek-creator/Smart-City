package kz.shymkent.smartcity.appointment.presentation;

import jakarta.validation.Valid;
import kz.shymkent.smartcity.appointment.application.*;
import kz.shymkent.smartcity.appointment.domain.Appointment;
import kz.shymkent.smartcity.appointment.infrastructure.AppointmentRepository;
import kz.shymkent.smartcity.appointment.infrastructure.QrCodeGenerator;
import kz.shymkent.smartcity.appointment.infrastructure.TimeSlotRepository;
import kz.shymkent.smartcity.appointment.presentation.dto.AppointmentResponse;
import kz.shymkent.smartcity.appointment.presentation.dto.BookAppointmentRequest;
import kz.shymkent.smartcity.appointment.presentation.dto.GenerateSlotsRequest;
import kz.shymkent.smartcity.shared.dto.PageResponse;
import kz.shymkent.smartcity.shared.security.CurrentUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Mini-project #6 (Service Booking). Slot browsing is public (a citizen should be able
 *  to see availability before logging in); booking itself requires an account so there
 *  is someone to notify and someone the "max 3 active appointments" cap applies to. */
@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final GenerateTimeSlotsUseCase generateTimeSlotsUseCase;
    private final ListAvailableSlotsUseCase listAvailableSlotsUseCase;
    private final BookAppointmentUseCase bookAppointmentUseCase;
    private final CancelAppointmentUseCase cancelAppointmentUseCase;
    private final ManageAppointmentUseCase manageAppointmentUseCase;
    private final AppointmentRepository appointmentRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final QrCodeGenerator qrCodeGenerator;

    public AppointmentController(GenerateTimeSlotsUseCase generateTimeSlotsUseCase,
                                  ListAvailableSlotsUseCase listAvailableSlotsUseCase,
                                  BookAppointmentUseCase bookAppointmentUseCase,
                                  CancelAppointmentUseCase cancelAppointmentUseCase,
                                  ManageAppointmentUseCase manageAppointmentUseCase,
                                  AppointmentRepository appointmentRepository, TimeSlotRepository timeSlotRepository,
                                  QrCodeGenerator qrCodeGenerator) {
        this.generateTimeSlotsUseCase = generateTimeSlotsUseCase;
        this.listAvailableSlotsUseCase = listAvailableSlotsUseCase;
        this.bookAppointmentUseCase = bookAppointmentUseCase;
        this.cancelAppointmentUseCase = cancelAppointmentUseCase;
        this.manageAppointmentUseCase = manageAppointmentUseCase;
        this.appointmentRepository = appointmentRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.qrCodeGenerator = qrCodeGenerator;
    }

    @GetMapping("/slots")
    @PreAuthorize("permitAll()")
    public List<SlotSummary> slots(@RequestParam UUID serviceId, @RequestParam Instant from, @RequestParam Instant to) {
        if (!to.isAfter(from) || java.time.Duration.between(from, to).toDays() > 62) {
            throw new kz.shymkent.smartcity.shared.exception.ValidationException("Choose a period of up to two months.");
        }
        return listAvailableSlotsUseCase.availableForService(serviceId, from, to);
    }

    @GetMapping("/staff/slots")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public List<SlotSummary> schedule(@RequestParam UUID serviceId, @RequestParam Instant from, @RequestParam Instant to) {
        manageAppointmentUseCase.requireServiceAccess(serviceId);
        return timeSlotRepository.findByServiceIdAndStartsAtBetweenOrderByStartsAtAsc(serviceId, from, to)
                .stream().map(SlotSummary::from).toList();
    }

    @PostMapping("/slots")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Map<String, Integer>> generateSlots(@Valid @RequestBody GenerateSlotsRequest request) {
        int created = generateTimeSlotsUseCase.generate(request.serviceId(), request.staffId(), request.windowStart(),
                request.windowEnd(), request.capacityPerSlot());
        return ResponseEntity.status(201).body(Map.of("created", created));
    }

    @PostMapping
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<AppointmentResponse> book(@Valid @RequestBody BookAppointmentRequest request) {
        Appointment appointment = bookAppointmentUseCase.book(CurrentUser.requireUserId(), request.timeSlotId());
        return ResponseEntity.status(201).body(view(appointment, true));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CITIZEN')")
    public PageResponse<AppointmentResponse> mine(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(appointmentRepository.findByCitizenIdOrderByBookedAtDesc(CurrentUser.requireUserId(), pageable(page, size)),
                a -> view(a, a.getStatus() == kz.shymkent.smartcity.appointment.domain.AppointmentStatus.BOOKED));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public List<AppointmentResponse> forSlot(@RequestParam UUID timeSlotId) {
        manageAppointmentUseCase.requireSlotAccess(timeSlotId);
        return appointmentRepository.findByTimeSlotIdIn(List.of(timeSlotId)).stream()
                .map(a -> view(a, false)).toList();
    }

    @GetMapping("/by-reference/{code}")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public AppointmentResponse byReference(@PathVariable String code) {
        return view(manageAppointmentUseCase.byReference(code), false);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<Void> cancel(@PathVariable UUID id) {
        cancelAppointmentUseCase.cancel(id, CurrentUser.requireUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/check-in")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')")
    public ResponseEntity<Void> checkIn(@PathVariable UUID id) {
        manageAppointmentUseCase.checkIn(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')")
    public ResponseEntity<Void> complete(@PathVariable UUID id) {
        manageAppointmentUseCase.complete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/no-show")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')")
    public ResponseEntity<Void> noShow(@PathVariable UUID id) {
        manageAppointmentUseCase.markNoShow(id);
        return ResponseEntity.noContent().build();
    }

    private AppointmentResponse view(Appointment a, boolean withQr) {
        var slot = timeSlotRepository.findById(a.getTimeSlotId()).orElseThrow();
        return AppointmentResponse.from(a, slot, withQr
                ? Base64.getEncoder().encodeToString(qrCodeGenerator.generatePng(a.getReferenceCode(), 300)) : null);
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.clamp(page, 0, 100_000), Math.min(Math.max(size, 1), 100));
    }
}
