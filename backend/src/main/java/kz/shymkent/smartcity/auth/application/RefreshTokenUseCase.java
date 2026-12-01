package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.domain.AuthTokens;
import kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.shymkent.smartcity.auth.infrastructure.SessionRepository;
import kz.shymkent.smartcity.auth.infrastructure.UserSession;
import kz.shymkent.smartcity.shared.exception.UnauthorizedException;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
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

    public RefreshTokenUseCase(SessionRepository sessionRepository, UserRepository userRepository,
                                RefreshTokenGenerator refreshTokenGenerator,
                                IssueTokensForUserUseCase issueTokensForUserUseCase, RefreshTokenReplayDefense replayDefense) {
        this.sessionRepository = sessionRepository;
        this.userRepository = userRepository;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.issueTokensForUserUseCase = issueTokensForUserUseCase;
        this.replayDefense = replayDefense;
    }

    @Transactional
    public AuthTokens refresh(String rawRefreshToken, String ipAddress, String userAgent) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Missing refresh token.");
        }
        String hash = refreshTokenGenerator.hash(rawRefreshToken);
        UserSession session = sessionRepository.findByRefreshTokenHash(hash)
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired session."));

        if (session.getRevokedAt() != null) {
            replayDefense.revokeAll(session.getUserId());
            throw new UnauthorizedException("Refresh token reuse detected; sessions revoked.");
        }
        if (!session.isActive()) throw new UnauthorizedException("Invalid or expired session.");

        User user = userRepository.findById(session.getUserId())
                .orElseThrow(() -> new UnauthorizedException("Invalid or expired session."));

        if (user.getStatus() != kz.shymkent.smartcity.user.domain.UserStatus.ACTIVE ||
                (user.getRole().isStaffRole() && user.isMfaEnabled() && !session.isMfaVerified())) {
            throw new UnauthorizedException("Sign in again to verify the session.");
        }
        session.revoke();
        sessionRepository.save(session);

        return issueTokensForUserUseCase.issue(user, ipAddress, userAgent);
    }
}
