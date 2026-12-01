package kz.shymkent.smartcity.auth.presentation.dto;

import jakarta.validation.constraints.NotBlank;

public record RegisterRequest(
        @NotBlank @jakarta.validation.constraints.Email @jakarta.validation.constraints.Size(max = 254) String email,
        String phone,
        @NotBlank @jakarta.validation.constraints.Size(max = 128) String password,
        @NotBlank @jakarta.validation.constraints.Size(max = 200) String fullName,
        @jakarta.validation.constraints.Pattern(regexp = "kk|ru|en|") String preferredLanguage
) {}
