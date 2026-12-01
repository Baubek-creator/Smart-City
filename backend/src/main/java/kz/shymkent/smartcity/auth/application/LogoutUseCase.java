package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.domain.event.AuthAuditEvent;
import kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.shymkent.smartcity.auth.infrastructure.SessionRepository;
import kz.shymkent.smartcity.auth.infrastructure.UserSession;
import kz.shymkent.smartcity.shared.event.DomainEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class LogoutUseCase {

    private final SessionRepository sessionRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final DomainEventPublisher eventPublisher;

    public LogoutUseCase(SessionRepository sessionRepository, RefreshTokenGenerator refreshTokenGenerator,
                          DomainEventPublisher eventPublisher) {
        this.sessionRepository = sessionRepository;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void logout(UUID userId, String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            sessionRepository.findByRefreshTokenHash(refreshTokenGenerator.hash(rawRefreshToken))
                    .ifPresent(UserSession::revoke);
        }
        eventPublisher.publish(AuthAuditEvent.loggedOut(userId));
    }

    /** Used by "sign out everywhere" / forced session termination (Phase 4 & 13). */
    @Transactional
    public void revokeSession(UUID sessionId) {
        sessionRepository.findById(sessionId).ifPresent(UserSession::revoke);
    }
}
