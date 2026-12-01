package kz.shymkent.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RatingRequest(@Min(1) @Max(5) short rating, @jakarta.validation.constraints.Size(max = 1000) String comment) {
}
