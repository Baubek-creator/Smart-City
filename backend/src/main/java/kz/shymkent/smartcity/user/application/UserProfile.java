package kz.shymkent.smartcity.user.application;

import kz.shymkent.smartcity.shared.security.Role;

import java.util.UUID;

/** Read model returned by {@code GET /api/users/me} — deliberately not the JPA entity
 *  itself, so the wire shape can evolve independently of persistence. */
public record UserProfile(
        UUID userId,
        String email,
        String fullName,
        Role role,
        String userType,
        UUID departmentId,
        String preferredLanguage,
        boolean mfaEnabled
) {}
