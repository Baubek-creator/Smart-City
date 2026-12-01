package kz.shymkent.smartcity.fleet.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record RecordPositionRequest(@NotNull Double latitude, @NotNull Double longitude, BigDecimal speedKmh,
                                     Short headingDegrees) {
}
