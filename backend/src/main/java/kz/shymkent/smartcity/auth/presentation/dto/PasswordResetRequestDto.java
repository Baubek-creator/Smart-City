package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequestDto(@NotBlank String email) {}
