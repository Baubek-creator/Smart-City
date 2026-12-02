package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.AuthTokens;
import kz.almaty.smartcity.auth.domain.event.AuthAuditEvent;
import kz.almaty.smartcity.auth.infrastructure.MfaSecretProtector;
import kz.almaty.smartcity.shared.event.DomainEventPublisher;
import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import kz.almaty.smartcity.shared.exception.ValidationException;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class VerifyMfaUseCase {

    private final UserRepository userRepository;
    private final TotpGuard totp;
    private final MfaSecretProtector protector;
    private final IssueTokensForUserUseCase issueTokensForUserUseCase;
    private final DomainEventPublisher eventPublisher;
    private final org.springframework.context.ApplicationEventPublisher notices;

    public VerifyMfaUseCase(UserRepository userRepository, TotpGuard totp,
                             IssueTokensForUserUseCase issueTokensForUserUseCase, DomainEventPublisher eventPublisher, MfaSecretProtector protector,
                             org.springframework.context.ApplicationEventPublisher notices) {
        this.notices = notices;
        this.userRepository = userRepository;
        this.totp = totp;
        this.protector = protector;
        this.issueTokensForUserUseCase = issueTokensForUserUseCase;
        this.eventPublisher = eventPublisher;
    }

    /**
     * On success, returns a brand new token pair with {@code mfaPending=false} baked
     * in — the client must swap its old (still mfaPending) token for this one
     * immediately, since {@code MfaEnforcementFilter} would otherwise keep rejecting
     * every non-auth endpoint until the old token's natural expiry.
     */
    @Transactional
    public AuthTokens verify(UUID userId, String code, String ipAddress, String userAgent) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        if (user.isMfaEnabled()) {
            throw new kz.almaty.smartcity.shared.exception.ConflictException("MFA is already enabled.");
        }
        if (user.getMfaSecret() == null) {
            throw new ValidationException("No MFA enrollment in progress for this account.");
        }
        if (!totp.consume(userId, protector.decrypt(user.getMfaSecret()), code)) {
            eventPublisher.publish(AuthAuditEvent.mfaVerificationFailed(userId));
            throw new ValidationException("Invalid verification code.");
        }
        user.confirmMfaEnrollment();
        userRepository.save(user);
        eventPublisher.publish(AuthAuditEvent.mfaEnrolled(user.getId()));
        notices.publishEvent(new kz.almaty.smartcity.notification.application.SecurityNotice(user.getId(), "MFA"));

        return issueTokensForUserUseCase.issue(user, ipAddress, userAgent);
    }
}
