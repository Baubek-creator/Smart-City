package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.infrastructure.SessionRepository;
import kz.shymkent.smartcity.auth.infrastructure.UserSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

/** New transaction survives the UnauthorizedException thrown by refresh() on replay. */
@Service
public class RefreshTokenReplayDefense {
    private final SessionRepository sessions;
    public RefreshTokenReplayDefense(SessionRepository sessions) { this.sessions = sessions; }
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeAll(UUID userId) {
        sessions.findByUserIdAndRevokedAtIsNull(userId).forEach(UserSession::revoke);
    }
}
