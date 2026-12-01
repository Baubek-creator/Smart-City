package kz.shymkent.smartcity.auth.presentation.dto;

import java.time.Instant;
import java.util.UUID;

public record SessionResponse(
        UUID id,
        Instant issuedAt,
        Instant expiresAt,
        String ipAddress,
        String userAgent
) {}
