package kz.almaty.smartcity.auth.domain.event;

import kz.almaty.smartcity.shared.event.AbstractDomainEvent;
import kz.almaty.smartcity.shared.event.DomainAuditableEvent;

import java.util.UUID;

/**
 * Every authentication-relevant occurrence (login success/failure, lockout, MFA
 * enroll/verify, password reset, logout) — consumed generically by the {@code audit}
 * module (Phase 13) via its {@code DomainAuditableEvent} listener, and consumed
 * specifically by the {@code notification} module (Phase 12) for password-reset emails.
 */
public class AuthAuditEvent extends AbstractDomainEvent implements DomainAuditableEvent {

    private final UUID actorUserId;
    private final String action;
    private final UUID targetId;
    private final String details;

    private AuthAuditEvent(UUID actorUserId, String action, UUID targetId, String details) {
        this.actorUserId = actorUserId;
        this.action = action;
        this.targetId = targetId;
        this.details = details;
    }

    public static AuthAuditEvent loginSucceeded(UUID userId) {
        return loginSucceeded(userId, "password");
    }

    /** {@code factors}: what was checked, for example {@code password} or {@code password+totp} (ASVS 16.3.1). */
    public static AuthAuditEvent loginSucceeded(UUID userId, String factors) {
        return new AuthAuditEvent(userId, "LOGIN_SUCCEEDED", userId, "User logged in successfully. Factors: " + factors + ".");
    }

    public static AuthAuditEvent sessionRefreshed(UUID userId) {
        return new AuthAuditEvent(userId, "SESSION_REFRESHED", userId, "Session refreshed with a rotated refresh token.");
    }

    public static AuthAuditEvent sessionRefreshFailed(UUID userId, String reason) {
        return new AuthAuditEvent(userId, "SESSION_REFRESH_FAILED", userId, "Refresh refused (" + reason + ").");
    }

    public static AuthAuditEvent mfaVerificationFailed(UUID userId) {
        return new AuthAuditEvent(userId, "MFA_VERIFICATION_FAILED", userId, "Wrong code while enrolling MFA.");
    }

    public static AuthAuditEvent loginFailed(UUID userId, String emailAttempted, String reason) {
        return new AuthAuditEvent(userId, "LOGIN_FAILED", userId,
                "Failed login attempt for " + maskEmail(emailAttempted) + " (" + reason + ").");
    }

    public static AuthAuditEvent accountLocked(UUID userId) {
        return new AuthAuditEvent(userId, "ACCOUNT_LOCKED", userId, "Account locked after repeated failed logins.");
    }

    public static AuthAuditEvent mfaEnrolled(UUID userId) {
        return new AuthAuditEvent(userId, "MFA_ENROLLED", userId, "MFA enrollment completed.");
    }

    public static AuthAuditEvent passwordResetRequested(UUID userId) {
        return new AuthAuditEvent(userId, "PASSWORD_RESET_REQUESTED", userId, "Password reset requested.");
    }

    public static AuthAuditEvent passwordResetCompleted(UUID userId) {
        return new AuthAuditEvent(userId, "PASSWORD_RESET_COMPLETED", userId, "Password reset completed; all sessions revoked.");
    }

    public static AuthAuditEvent loggedOut(UUID userId) {
        return new AuthAuditEvent(userId, "LOGOUT", userId, "User logged out.");
    }

    public static AuthAuditEvent registered(UUID userId) {
        return new AuthAuditEvent(userId, "CITIZEN_REGISTERED", userId, "Citizen self-registration completed.");
    }

    private static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "unknown";
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String masked = local.length() <= 2 ? "**" : local.charAt(0) + "***" + local.charAt(local.length() - 1);
        return masked + email.substring(at);
    }

    @Override public UUID actorUserId() { return actorUserId; }
    @Override public String action() { return action; }
    @Override public String targetType() { return "user"; }
    @Override public UUID targetId() { return targetId; }
    @Override public String details() { return details; }
}
