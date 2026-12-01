package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record RegisterRequest(
        @NotBlank String email,
        String phone,
        @NotBlank String password,
        @NotBlank String fullName,
        String preferredLanguage
) {}
