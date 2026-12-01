package kz.shymkent.smartcity.complaint.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record SubmitComplaintRequest(
        String categoryCode,          // optional -- blank/omitted lets the AI classifier (mini-project #7) decide
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 5000) String description,
        Double latitude,
        Double longitude,
        @Size(max = 500) String addressText,
        UUID districtId
) {
}
