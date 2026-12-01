package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.domain.event.AuthAuditEvent;
import kz.shymkent.smartcity.auth.infrastructure.PasswordResetToken;
import kz.shymkent.smartcity.auth.infrastructure.PasswordResetTokenRepository;
import kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.shymkent.smartcity.shared.event.DomainEventPublisher;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import kz.shymkent.smartcity.notification.application.SendPasswordResetMail;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Always returns successfully to the caller regardless of whether the email matched an
 * account (never reveal account existence). The actual reset link/email is delivered by
 * the {@code notification} module (Phase 12); until that module exists, delivery is
 * stubbed as a structured log line — the token TTL and hashing behavior are already
 * exactly what production needs, so nothing here has to change when Phase 12 lands.
 */
@Service
public class RequestPasswordResetUseCase {

    private static final Logger log = LoggerFactory.getLogger(RequestPasswordResetUseCase.class);
    private static final int TOKEN_TTL_MINUTES = 30;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final RefreshTokenGenerator tokenGenerator; // reused: same "random + SHA-256 hash" shape
    private final DomainEventPublisher eventPublisher;
    private final ApplicationEventPublisher appEvents;

    public RequestPasswordResetUseCase(UserRepository userRepository, PasswordResetTokenRepository tokenRepository,
                                        RefreshTokenGenerator tokenGenerator, DomainEventPublisher eventPublisher, ApplicationEventPublisher appEvents) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.tokenGenerator = tokenGenerator;
        this.eventPublisher = eventPublisher;
        this.appEvents = appEvents;
    }

    @Transactional
    public void requestReset(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return; // do not reveal account existence
        }

        String rawToken = tokenGenerator.generateRaw();
        Instant expiresAt = Instant.now().plus(TOKEN_TTL_MINUTES, ChronoUnit.MINUTES);
        tokenRepository.save(new PasswordResetToken(user.getId(), tokenGenerator.hash(rawToken), expiresAt));

        // Never log reset tokens; deliver asynchronously after database commit.
        appEvents.publishEvent(new SendPasswordResetMail(user.getEmail(), rawToken));

        eventPublisher.publish(AuthAuditEvent.passwordResetRequested(user.getId()));
    }
}
