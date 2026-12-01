package kz.shymkent.smartcity.auth.domain;

import java.util.UUID;

/**
 * Outcome of {@code LoginUseCase}. Three shapes:
 * <ul>
 *   <li>{@link Status#MFA_REQUIRED} — password correct, account already has MFA
 *       enrolled, waiting on a TOTP code. Carries no tokens yet.</li>
 *   <li>{@link Status#MFA_SETUP_REQUIRED} — password correct, but this is a staff
 *       account that has never enrolled MFA (BR-AUTH-01). Carries a token pair with
 *       {@code mfaPending=true} baked in, scoped by {@code MfaEnforcementFilter} to
 *       only {@code /api/auth/**} until enrollment completes.</li>
 *   <li>{@link Status#SUCCESS} — fully authenticated, ordinary token pair.</li>
 * </ul>
 */
public record LoginResult(Status status, UUID userId, AuthTokens tokens) {

    public enum Status { SUCCESS, MFA_REQUIRED, MFA_SETUP_REQUIRED }

    public static LoginResult mfaRequired(UUID userId) {
        return new LoginResult(Status.MFA_REQUIRED, userId, null);
    }

    public static LoginResult mfaSetupRequired(UUID userId, AuthTokens tokens) {
        return new LoginResult(Status.MFA_SETUP_REQUIRED, userId, tokens);
    }

    public static LoginResult success(UUID userId, AuthTokens tokens) {
        return new LoginResult(Status.SUCCESS, userId, tokens);
    }
}
