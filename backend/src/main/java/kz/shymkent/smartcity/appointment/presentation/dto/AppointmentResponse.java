package kz.shymkent.smartcity.appointment.presentation.dto;

import kz.shymkent.smartcity.appointment.domain.Appointment;
import kz.shymkent.smartcity.appointment.domain.AppointmentStatus;

import java.time.Instant;
import java.util.UUID;

public record AppointmentResponse(UUID id, String referenceCode, UUID timeSlotId, AppointmentStatus status,
                                   Instant bookedAt, String qrCodePngBase64) {
    public static AppointmentResponse from(Appointment a, String qrCodePngBase64) {
        return new AppointmentResponse(a.getId(), a.getReferenceCode(), a.getTimeSlotId(), a.getStatus(),
                a.getBookedAt(), qrCodePngBase64);
    }
}
