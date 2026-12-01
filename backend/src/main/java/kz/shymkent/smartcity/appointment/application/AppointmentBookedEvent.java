package kz.shymkent.smartcity.appointment.application;

import java.time.Instant;
import java.util.UUID;

public record AppointmentBookedEvent(UUID citizenId, String referenceCode, Instant startsAt) {
}
