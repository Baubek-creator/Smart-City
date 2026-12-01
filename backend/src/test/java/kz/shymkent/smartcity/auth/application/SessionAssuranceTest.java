package kz.shymkent.smartcity.auth.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.shymkent.smartcity.auth.infrastructure.SessionRepository;
import kz.shymkent.smartcity.auth.infrastructure.UserSession;
import kz.shymkent.smartcity.shared.exception.UnauthorizedException;
import kz.shymkent.smartcity.shared.security.Role;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.domain.UserStatus;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class SessionAssuranceTest {
    private RefreshTokenUseCase replay(boolean withinGrace, RefreshTokenReplayDefense defense) {
        var sessions = mock(SessionRepository.class);
        var tokens = mock(RefreshTokenGenerator.class);
        var rotated = mock(kz.shymkent.smartcity.auth.infrastructure.RotatedTokens.class);
        var session = new UserSession(UUID.randomUUID(), "new", Instant.now().plusSeconds(600), null, null, false);
        var id = UUID.randomUUID();
        when(tokens.hash("old")).thenReturn("old-hash");
        when(rotated.find("old-hash")).thenReturn(Optional.of(
                new kz.shymkent.smartcity.auth.infrastructure.RotatedTokens.Rotated(id, withinGrace)));
        when(sessions.findById(id)).thenReturn(Optional.of(session));
        return new RefreshTokenUseCase(sessions, mock(UserRepository.class), tokens, mock(IssueTokensForUserUseCase.class),
                defense, rotated);
    }

    @Test
    void secondTabIsAskedToRetryAndNobodyIsSignedOut() {
        var defense = mock(RefreshTokenReplayDefense.class);
        assertThrows(kz.shymkent.smartcity.shared.exception.ConflictException.class,
                () -> replay(true, defense).refresh("old", null, null));
        verifyNoInteractions(defense);
    }

    @Test
    void lateReuseRevokesEverySession() {
        var defense = mock(RefreshTokenReplayDefense.class);
        assertThrows(UnauthorizedException.class, () -> replay(false, defense).refresh("old", null, null));
        verify(defense).revokeAll(any());
    }

    @Test
    void refreshRequiresVerifiedStaffSessionAfterEnrollment() {
        var sessions = mock(SessionRepository.class);
        var users = mock(UserRepository.class);
        var tokens = mock(RefreshTokenGenerator.class);
        var issuer = mock(IssueTokensForUserUseCase.class);
        var owner = UUID.randomUUID();
        var pending = new UserSession(owner, "test", Instant.now().plusSeconds(600), null, null, false);
        when(tokens.hash("sample")).thenReturn("test");
        when(sessions.findByRefreshTokenHash("test")).thenReturn(Optional.of(pending));
        var user = mock(User.class);
        when(user.getStatus()).thenReturn(UserStatus.ACTIVE);
        when(user.getRole()).thenReturn(Role.DEPARTMENT_STAFF);
        when(user.isMfaEnabled()).thenReturn(true);
        when(users.findById(owner)).thenReturn(Optional.of(user));
        var refresh = new RefreshTokenUseCase(sessions,users,tokens,issuer,mock(RefreshTokenReplayDefense.class),
                mock(kz.shymkent.smartcity.auth.infrastructure.RotatedTokens.class));
        assertThrows(UnauthorizedException.class, () -> refresh.refresh("sample",null,null));
        verifyNoInteractions(issuer);
    }
}
