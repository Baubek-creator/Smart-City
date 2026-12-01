package kz.shymkent.smartcity.auth.presentation.dto;

import java.util.UUID;

public record LoginResponse(
        String status,      // SUCCESS | MFA_REQUIRED | MFA_SETUP_REQUIRED
        UUID userId,
        String accessToken  // null only when status == MFA_REQUIRED
) {}
