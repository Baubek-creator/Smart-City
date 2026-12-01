package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequestDto(@NotBlank @jakarta.validation.constraints.Size(max = 256) String email) {}
