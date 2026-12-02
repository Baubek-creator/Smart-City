package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.AuthTokens;
import kz.almaty.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.almaty.smartcity.auth.infrastructure.SessionRepository;
import kz.almaty.smartcity.auth.infrastructure.UserSession;
import kz.almaty.smartcity.shared.exception.UnauthorizedException;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rotates refresh tokens on every use (the presented raw token's session is revoked and
 * a brand new one issued via {@link IssueTokensForUserUseCase}) — limits the blast
 * radius if a refresh token is ever stolen, since a stolen-then-reused token will
 * collide with a session already revoked by the legitimate client's next refresh.
 */
@Service
public class RefreshTokenUseCase {

    private final SessionRepository sessionRepository;
    private final UserRepository userRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final IssueTokensForUserUseCase issueTokensForUserUseCase;
    private final RefreshTokenReplayDefense replayDefense;
    private final kz.almaty.smartcity.auth.infrastructure.RotatedTokens rotated;

    public RefreshTokenUseCase(SessionRepository sessionRepository, UserRepository userRepository,
                                RefreshTokenGenerator refreshTokenGenerator,
                                IssueTokensForUserUseCase issueTokensForUserUseCase, RefreshTokenReplayDefense replayDefense,
                                kz.almaty.smartcity.auth.infrastructure.RotatedTokens rotated) {
        this.rotated = rotated;
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.issueTokensForUserUseCase = issueTokensForUserUseCase;
        this.replayDefense = replayDefense;
    }

    private kz.almaty.smartcity.shared.event.DomainEventPublisher events;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void auditEvents(kz.almaty.smartcity.shared.event.DomainEventPublisher events) {
        this.events = events;
    }

    /**
     * Every refresh with a token, accepted or refused, is an authentication event (ASVS 16.3.1).
     * A visitor without any token is not an attempt and is not recorded.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthTokens refresh(String rawRefreshToken, String ipAddress, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Missing refresh token.");
        }
        try {
            return rotate(rawRefreshToken);
        } catch (UnauthorizedException e) {
            if (events != null) events.publish(kz.almaty.smartcity.auth.domain.event.AuthAuditEvent.sessionRefreshFailed(null, e.getMessage()));
            throw e;
        }
    }

    private AuthTokens rotate(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Missing refresh token.");
        }
        String hash = refreshTokenGenerator.hash(rawRefreshToken);
        UserSession session = sessionRepository.findByRefreshTokenHash(hash).orElse(null);
        if (session == null) {
            var earlier = rotated.find(hash).orElseThrow(() -> new UnauthorizedException("Invalid or expired session."));
            if (earlier.withinGrace()) {
                // Another tab has just refreshed: the browser already holds the new cookie.
                throw new kz.almaty.smartcity.shared.exception.ConflictException("The session was refreshed elsewhere. Retry.");
            }
            sessionRepository.findById(earlier.sessionId()).ifPresent(s -> replayDefense.revokeAll(s.getUserId()));
            throw new UnauthorizedException("Refresh token reuse detected; sessions revoked.");
        }

        if (session.getRevokedAt() != null) {
            throw new UnauthorizedException("Invalid or expired session.");
        }
        if (!session.isActive()) throw new UnauthorizedException("Invalid or expired session.");

        User user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired session."));

        if (user.getStatus() != kz.almaty.smartcity.user.domain.UserStatus.ACTIVE ||
                (user.getRole().isStaffRole() && user.isMfaEnabled() && !session.isMfaVerified())) {
            throw new UnauthorizedException("Sign in again to verify the session.");
        }
        var idle = user.getRole().isStaffRole() ? java.time.Duration.ofMinutes(60) : java.time.Duration.ofDays(7);
        if (session.idleSince(java.time.Instant.now().minus(idle))) {
            session.revoke();
            throw new UnauthorizedException("Sign in again.");
        }
        rotated.remember(hash, session.getId());
        AuthTokens tokens = issueTokensForUserUseCase.rotate(user, session);
        if (events != null) events.publish(kz.almaty.smartcity.auth.domain.event.AuthAuditEvent.sessionRefreshed(user.getId()));
        return tokens;
    }
}
