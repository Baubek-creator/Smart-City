package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.AuthTokens;
import kz.almaty.smartcity.auth.domain.LoginResult;
import kz.almaty.smartcity.auth.domain.event.AuthAuditEvent;
import kz.almaty.smartcity.auth.infrastructure.MfaSecretProtector;
import kz.almaty.smartcity.shared.config.AppSecurityProperties;
import kz.almaty.smartcity.shared.event.DomainEventPublisher;
import kz.almaty.smartcity.shared.exception.AccountLockedException;
import kz.almaty.smartcity.shared.exception.UnauthorizedException;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.domain.UserStatus;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * BR-AUTH-03 (lockout), BR-AUTH-01/02 (MFA), SR-AUTH-02 (Argon2id) all converge here.
 * Deliberately bypasses Spring Security's {@code AuthenticationManager} /
 * {@code UserDetailsService} indirection — for a stateless JWT-only API, checking the
 * password directly against the stored hash is simpler and just as safe, and keeps this
 * use case readable top-to-bottom instead of split across framework SPI classes.
 */
@Service
public class LoginUseCase {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final IssueTokensForUserUseCase issueTokensForUserUseCase;
    private final TotpGuard totp;
    private final AppSecurityProperties properties;
    private final DomainEventPublisher eventPublisher;
    private final String fakePasswordHash;
    private final MfaSecretProtector protector;
    private final SessionEnder sessions;
    private final org.springframework.context.ApplicationEventPublisher notices;

    public LoginUseCase(UserRepository userRepository, PasswordEncoder passwordEncoder,
                         IssueTokensForUserUseCase issueTokensForUserUseCase, TotpGuard totp,
                         AppSecurityProperties properties, DomainEventPublisher eventPublisher, MfaSecretProtector protector,
                        SessionEnder sessions, org.springframework.context.ApplicationEventPublisher notices) {
        this.sessions = sessions;
        this.notices = notices;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.issueTokensForUserUseCase = issueTokensForUserUseCase;
        this.totp = totp;
        this.properties = properties;
        this.eventPublisher = eventPublisher;
        this.protector = protector;
        this.fakePasswordHash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
    }

    @Transactional(noRollbackFor = {UnauthorizedException.class, AccountLockedException.class})
    public LoginResult login(String rawEmail, String rawPassword, String mfaCode, String ipAddress, String userAgent) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase();

        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            // Always spend the Argon2 verification cost for unknown addresses too.
            passwordEncoder.matches(rawPassword == null ? "" : rawPassword, fakePasswordHash);
            eventPublisher.publish(AuthAuditEvent.loginFailed(null, email, "NO_SUCH_ACCOUNT"));
            throw new UnauthorizedException("Invalid credentials.");
        }

        if (!passwordEncoder.matches(rawPassword == null ? "" : rawPassword, user.getPasswordHash())) {
            // Do not allow any unauthenticated attacker to lock a victim by guessing 5 passwords.
            // IP throttling is enforced before this use case; monitor distributed attacks centrally.
            eventPublisher.publish(AuthAuditEvent.loginFailed(user.getId(), email, "BAD_PASSWORD"));
            throw new UnauthorizedException("Invalid credentials.");
        }

        if (user.isLocked()) {
            eventPublisher.publish(AuthAuditEvent.loginFailed(user.getId(), email, "ACCOUNT_LOCKED"));
            throw new AccountLockedException("Account is temporarily locked due to repeated failed attempts. Please try again later.");
        }

        if (user.getStatus() != UserStatus.ACTIVE) {
            eventPublisher.publish(AuthAuditEvent.loginFailed(user.getId(), email, "NOT_ACTIVE"));
            throw new UnauthorizedException("Invalid credentials.");
        }

        if (user.isMfaEnabled()) {
            if (mfaCode == null || mfaCode.isBlank()) {
                return LoginResult.mfaRequired(user.getId());
            }
            if (!totp.consume(user.getId(), protector.decrypt(user.getMfaSecret()), mfaCode)) {
                user.registerFailedLogin(properties.getLockout().getMaxAttempts(), properties.getLockout().getLockoutMinutes());
                userRepository.save(user);
                eventPublisher.publish(AuthAuditEvent.loginFailed(user.getId(), email, "BAD_MFA_CODE"));
                throw new UnauthorizedException("Invalid credentials.");
            }
        }

        if (passwordEncoder.upgradeEncoding(user.getPasswordHash())) user.upgradePasswordHash(passwordEncoder.encode(rawPassword));
        boolean newDevice = userAgent != null && sessions.isUnseenDevice(user.getId(), userAgent);
        user.registerSuccessfulLogin();
        userRepository.save(user);

        // BR-AUTH-01: a staff member with MFA not yet enrolled still gets a token pair
        // here (mfaPending=true inside it) so they have a valid session to call
        // /api/auth/mfa/enroll + /verify with; MfaEnforcementFilter rejects every other
        // endpoint until enrollment completes and a fresh token is issued.
        AuthTokens tokens = issueTokensForUserUseCase.issue(user, ipAddress, userAgent);
        eventPublisher.publish(AuthAuditEvent.loginSucceeded(user.getId(), user.isMfaEnabled() ? "password+totp" : "password"));
        if (newDevice) notices.publishEvent(new kz.almaty.smartcity.notification.application.SecurityNotice(user.getId(), "NEW_DEVICE"));

        boolean mfaSetupRequired = user.getRole().isStaffRole() && !user.isMfaEnabled();
        if (mfaSetupRequired) {
            // Told apart from plain SUCCESS explicitly (rather than making the frontend
            // decode the JWT to read mfaPending) so AuthContext can route straight to
            // the MFA enrollment screen.
            return LoginResult.mfaSetupRequired(user.getId(), tokens);
        }
        return LoginResult.success(user.getId(), tokens);
    }
}
