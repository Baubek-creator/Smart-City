package kz.shymkent.smartcity.appointment.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

public record GenerateSlotsRequest(@NotNull UUID serviceId, UUID staffId, @NotNull Instant windowStart,
                                    @NotNull Instant windowEnd, int capacityPerSlot) {
}
