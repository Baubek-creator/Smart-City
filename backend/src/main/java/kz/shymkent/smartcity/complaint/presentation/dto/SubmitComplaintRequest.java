package kz.shymkent.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SubmitComplaintRequest(
        @jakarta.validation.constraints.Size(max = 40) String categoryCode,          // optional -- blank/omitted lets the AI classifier (mini-project #7) decide
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 5000) String description,
        @jakarta.validation.constraints.DecimalMin("-90") @jakarta.validation.constraints.DecimalMax("90") Double latitude,
        @jakarta.validation.constraints.DecimalMin("-180") @jakarta.validation.constraints.DecimalMax("180") Double longitude,
        @Size(max = 500) String addressText,
        UUID districtId
) {
}
