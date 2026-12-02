package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.PasswordPolicy;
import kz.almaty.smartcity.auth.domain.event.AuthAuditEvent;
import kz.almaty.smartcity.auth.infrastructure.*;
import kz.almaty.smartcity.shared.event.DomainEventPublisher;
import kz.almaty.smartcity.shared.exception.ValidationException;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Confirming a reset invalidates every existing session for the account (defense in
 *  depth: if the reset was triggered because credentials leaked, stale sessions built on
 *  the old password must not survive it). */
@Service
public class ConfirmPasswordResetUseCase {

    private kz.almaty.smartcity.auth.infrastructure.BreachedPasswords breached;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void breachedPasswords(kz.almaty.smartcity.auth.infrastructure.BreachedPasswords breached) {
        this.breached = breached;
    }


    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final RefreshTokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final DomainEventPublisher eventPublisher;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    private final org.springframework.context.ApplicationEventPublisher notices;

    public ConfirmPasswordResetUseCase(PasswordResetTokenRepository tokenRepository, UserRepository userRepository,
                                        SessionRepository sessionRepository, RefreshTokenGenerator tokenGenerator,
                                        PasswordEncoder passwordEncoder, DomainEventPublisher eventPublisher,
                                        org.springframework.jdbc.core.JdbcTemplate jdbc, org.springframework.context.ApplicationEventPublisher notices) {
        this.jdbc = jdbc;
        this.notices = notices;
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.tokenGenerator = tokenGenerator;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void confirm(String rawToken, String newPassword) {
        String hash = tokenGenerator.hash(rawToken == null ? "" : rawToken);
        PasswordResetToken token = tokenRepository.findByTokenHash(hash)
                .filter(PasswordResetToken::isValid)
                .orElseThrow(() -> new ValidationException("This password reset link is invalid or has expired."));

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ValidationException("This password reset link is invalid or has expired."));

        PasswordPolicy.validate(newPassword, user.getEmail());
        if (breached != null) breached.check(newPassword);
        user.changePassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.markUsed();
        tokenRepository.saveAndFlush(token);
        if (token.isInvitation() && user.getStatus() == kz.almaty.smartcity.user.domain.UserStatus.PENDING_ACTIVATION) user.activate();
        jdbc.update("UPDATE identity.password_reset_tokens SET used_at = now() WHERE user_id = ? AND used_at IS NULL", user.getId());
        notices.publishEvent(new kz.almaty.smartcity.notification.application.SecurityNotice(user.getId(), "PASSWORD"));

        // Entities returned here are JPA-managed within this transaction; mutating them
        // is enough for dirty checking to persist the change at commit — no explicit
        // save() call needed.
        sessionRepository.findByUserIdAndRevokedAtIsNull(user.getId()).forEach(UserSession::revoke);

        eventPublisher.publish(AuthAuditEvent.passwordResetCompleted(user.getId()));
    }
}
