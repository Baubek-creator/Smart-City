package kz.shymkent.smartcity.ai.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ChatRequest(UUID sessionId, String accessToken, @NotBlank @Size(max = 4000) String message, String language) {
}
