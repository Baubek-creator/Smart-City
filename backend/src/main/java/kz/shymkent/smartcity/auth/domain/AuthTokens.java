package kz.shymkent.smartcity.auth.domain;

import java.time.Instant;

/** Issued-token pair returned to the client on successful login/refresh. */
public record AuthTokens(String accessToken, String refreshToken, Instant refreshExpiresAt) {
}
