package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record MfaVerifyRequest(@NotBlank @jakarta.validation.constraints.Size(max = 10) String code) {}
