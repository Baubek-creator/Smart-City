package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetConfirmDto(@NotBlank String token, @NotBlank String newPassword) {}
