/**
 * Phase 10 — Appointment Booking.
 *
 * <p>Citizen appointment scheduling with concurrency-safe slot management, reminders, check-in, no-show tracking.
 *
 * <p><b>Status: not yet implemented in this pass.</b> The folder structure below is
 * complete and matches the roadmap exactly; see {@code CONTINUATION.md} at the repo
 * root for the recommended build order. Each sub-package's {@code package-info.java}
 * lists the specific classes the roadmap calls for in that layer.
 *
 * <ul>
 *   <li>{@code domain} — Appointment, TimeSlot invariants (3-active-appointment cap, BR-APT-02).</li>
 *   <li>{@code application} — BookAppointmentUseCase, RescheduleUseCase, CheckInUseCase.</li>
 *   <li>{@code infrastructure} — TimeSlot/Appointment repositories backed by the EXCLUDE USING gist constraint as the authoritative concurrency guard.</li>
 *   <li>{@code presentation} — AppointmentController: GET /api/appointments/available-slots, POST /api/appointments, POST /api/appointments/{id}/check-in.</li>
 * </ul>
 */
package kz.shymkent.smartcity.appointment;
