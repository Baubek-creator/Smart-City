package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.event.AuthAuditEvent;
import kz.almaty.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.almaty.smartcity.auth.infrastructure.SessionRepository;
import kz.almaty.smartcity.auth.infrastructure.UserSession;
import kz.almaty.smartcity.shared.event.DomainEventPublisher;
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
