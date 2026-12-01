package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetConfirmDto(@NotBlank @jakarta.validation.constraints.Size(max = 256) String token, @NotBlank @jakarta.validation.constraints.Size(max = 256) String newPassword) {}
