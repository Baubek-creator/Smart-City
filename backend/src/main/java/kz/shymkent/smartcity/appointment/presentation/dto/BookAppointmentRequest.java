package kz.shymkent.smartcity.appointment.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record BookAppointmentRequest(@NotNull UUID timeSlotId) {
}
