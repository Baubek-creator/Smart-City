package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.domain.PasswordPolicy;
import kz.shymkent.smartcity.auth.domain.event.AuthAuditEvent;
import kz.shymkent.smartcity.auth.infrastructure.*;
import kz.shymkent.smartcity.shared.event.DomainEventPublisher;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Confirming a reset invalidates every existing session for the account (defense in
 *  depth: if the reset was triggered because credentials leaked, stale sessions built on
 *  the old password must not survive it). */
@Service
public class ConfirmPasswordResetUseCase {

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final RefreshTokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final DomainEventPublisher eventPublisher;

    public ConfirmPasswordResetUseCase(PasswordResetTokenRepository tokenRepository, UserRepository userRepository,
                                        SessionRepository sessionRepository, RefreshTokenGenerator tokenGenerator,
                                        PasswordEncoder passwordEncoder, DomainEventPublisher eventPublisher) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.tokenGenerator = tokenGenerator;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void confirm(String rawToken, String newPassword) {
        PasswordPolicy.validate(newPassword);

        String hash = tokenGenerator.hash(rawToken == null ? "" : rawToken);
        PasswordResetToken token = tokenRepository.findByTokenHash(hash)
                .filter(PasswordResetToken::isValid)
                .orElseThrow(() -> new ValidationException("This password reset link is invalid or has expired."));

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ValidationException("This password reset link is invalid or has expired."));

        user.changePassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.markUsed();
        tokenRepository.save(token);

        // Entities returned here are JPA-managed within this transaction; mutating them
        // is enough for dirty checking to persist the change at commit — no explicit
        // save() call needed.
        sessionRepository.findByUserIdAndRevokedAtIsNull(user.getId()).forEach(UserSession::revoke);

        eventPublisher.publish(AuthAuditEvent.passwordResetCompleted(user.getId()));
    }
}
