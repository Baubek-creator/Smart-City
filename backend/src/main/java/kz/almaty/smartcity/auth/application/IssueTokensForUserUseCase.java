package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.AuthTokens;
import kz.almaty.smartcity.auth.infrastructure.JwtTokenProvider;
import kz.almaty.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.almaty.smartcity.auth.infrastructure.SessionRepository;
import kz.almaty.smartcity.auth.infrastructure.UserSession;
import kz.almaty.smartcity.shared.config.AppSecurityProperties;
import kz.almaty.smartcity.shared.security.UserPrincipal;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.domain.UserType;
import kz.almaty.smartcity.user.infrastructure.StaffProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Single place that turns a {@code User} row into a fresh access+refresh token pair.
 * Shared by {@link LoginUseCase}, {@link RefreshTokenUseCase}, and the MFA-verify flow
 * (which needs to reissue a token with {@code mfaPending=false} the instant enrollment
 * completes, rather than waiting for the old, still-pending token to expire).
 */
@Service
public class IssueTokensForUserUseCase {

    private final StaffProfileRepository staffProfileRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final SessionRepository sessionRepository;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final AppSecurityProperties properties;

    public IssueTokensForUserUseCase(StaffProfileRepository staffProfileRepository, JwtTokenProvider jwtTokenProvider,
                                      SessionRepository sessionRepository, RefreshTokenGenerator refreshTokenGenerator,
                                      AppSecurityProperties properties) {
        this.staffProfileRepository = staffProfileRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.sessionRepository = sessionRepository;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.properties = properties;
    }

    @Transactional
    public AuthTokens rotate(User user, UserSession session) {
        String rawRefresh = refreshTokenGenerator.generateRaw();
        Instant expiresAt = session.getExpiresAt(); // absolute lifetime: rotation never extends it
        session.rotate(refreshTokenGenerator.hash(rawRefresh), expiresAt);
        sessionRepository.saveAndFlush(session);
        return new AuthTokens(jwtTokenProvider.generateAccessToken(principal(user), session.getId()), rawRefresh, expiresAt);
    }

    private java.time.Duration lifetime(User user) {
        return user.getRole().isStaffRole() ? java.time.Duration.ofHours(12)
                : java.time.Duration.ofDays(properties.getJwt().getRefreshTokenTtlDays());
    }

    private UserPrincipal principal(User user) {
        UUID departmentId = user.getUserType() == UserType.STAFF
                ? staffProfileRepository.findById(user.getId()).map(sp -> sp.getDepartmentId()).orElse(null) : null;
        return new UserPrincipal(user.getId(), user.getEmail(), user.getRole(), departmentId, java.util.Set.of(), true,
                user.getRole().isStaffRole() && !user.isMfaEnabled());
    }

    @Transactional
    public AuthTokens issue(User user, String ipAddress, String userAgent) {
        UUID departmentId = null;
        if (user.getUserType() == UserType.STAFF) {
            departmentId = staffProfileRepository.findById(user.getId()).map(sp -> sp.getDepartmentId()).orElse(null);
        }
        boolean mfaPending = user.getRole().isStaffRole() && !user.isMfaEnabled();
        UserPrincipal principal = new UserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), departmentId, java.util.Set.of(), true, mfaPending);
        String rawRefresh = refreshTokenGenerator.generateRaw();
        Instant expiresAt = Instant.now().plus(lifetime(user));
        UserSession session = sessionRepository.saveAndFlush(new UserSession(user.getId(),
                refreshTokenGenerator.hash(rawRefresh), expiresAt, ipAddress, userAgent, user.isMfaEnabled()));
        String accessToken = jwtTokenProvider.generateAccessToken(principal, session.getId());

        return new AuthTokens(accessToken, rawRefresh, expiresAt);
    }
}
