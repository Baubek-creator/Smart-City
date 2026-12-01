package kz.shymkent.smartcity.auth.presentation;

import org.springframework.security.access.prepost.PreAuthorize;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kz.shymkent.smartcity.auth.application.VerifyCitizenEmailUseCase;
import kz.shymkent.smartcity.auth.application.*;
import kz.shymkent.smartcity.auth.domain.AuthTokens;
import kz.shymkent.smartcity.auth.domain.LoginResult;
import kz.shymkent.smartcity.auth.infrastructure.SessionRepository;
import kz.shymkent.smartcity.auth.infrastructure.UserSession;
import kz.shymkent.smartcity.auth.presentation.dto.*;
import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.shared.security.CurrentUser;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/**
 * Every endpoint here maps 1:1 to the API list in roadmap Phase 3. Access tokens travel
 * in the JSON body (client keeps them in memory, never localStorage — see frontend
 * Phase 3 tasks); refresh tokens travel only as an httpOnly, Secure, SameSite=Strict
 * cookie scoped to {@code /api/auth}, set/cleared exclusively by this controller.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE_NAME = "refresh_token";

    private final LoginUseCase loginUseCase;
    private final RefreshTokenUseCase refreshTokenUseCase;
    private final RegisterCitizenUseCase registerCitizenUseCase;
    private final RequestPasswordResetUseCase requestPasswordResetUseCase;
    private final ConfirmPasswordResetUseCase confirmPasswordResetUseCase;
    private final EnrollMfaUseCase enrollMfaUseCase;
    private final VerifyMfaUseCase verifyMfaUseCase;
    private final LogoutUseCase logoutUseCase;
    private final SessionRepository sessionRepository;
    private final VerifyCitizenEmailUseCase verifyCitizenEmailUseCase;
    @org.springframework.beans.factory.annotation.Value("${app.security.cookie-secure:true}")
    private boolean cookieSecure;

    public AuthController(LoginUseCase loginUseCase, RefreshTokenUseCase refreshTokenUseCase,
                           RegisterCitizenUseCase registerCitizenUseCase,
                           RequestPasswordResetUseCase requestPasswordResetUseCase,
                           ConfirmPasswordResetUseCase confirmPasswordResetUseCase,
                           EnrollMfaUseCase enrollMfaUseCase, VerifyMfaUseCase verifyMfaUseCase,
                           LogoutUseCase logoutUseCase, SessionRepository sessionRepository, VerifyCitizenEmailUseCase verifyCitizenEmailUseCase) {
        this.loginUseCase = loginUseCase;
        this.refreshTokenUseCase = refreshTokenUseCase;
        this.registerCitizenUseCase = registerCitizenUseCase;
        this.requestPasswordResetUseCase = requestPasswordResetUseCase;
        this.confirmPasswordResetUseCase = confirmPasswordResetUseCase;
        this.enrollMfaUseCase = enrollMfaUseCase;
        this.verifyMfaUseCase = verifyMfaUseCase;
        this.logoutUseCase = logoutUseCase;
        this.sessionRepository = sessionRepository;
        this.verifyCitizenEmailUseCase = verifyCitizenEmailUseCase;
    }

    @PostMapping("/login")
    @PreAuthorize("permitAll()")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        LoginResult result = loginUseCase.login(request.email(), request.password(), request.mfaCode(),
                clientIp(httpRequest), httpRequest.getHeader(HttpHeaders.USER_AGENT));

        if (result.status() == LoginResult.Status.MFA_REQUIRED) {
            return ResponseEntity.ok(new LoginResponse("MFA_REQUIRED", result.userId(), null));
        }

        String status = result.status() == LoginResult.Status.MFA_SETUP_REQUIRED ? "MFA_SETUP_REQUIRED" : "SUCCESS";
        return withRefreshCookie(result.tokens())
                .body(new LoginResponse(status, result.userId(), result.tokens().accessToken()));
    }

    @PostMapping("/register")
    @PreAuthorize("permitAll()")
    public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        UUID userId = registerCitizenUseCase.register(
                request.email(), request.phone(), request.password(), request.fullName(), request.preferredLanguage());
        return ResponseEntity.status(201).body(new RegisterResponse(userId));
    }

    @PostMapping("/email-verify")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> verifyEmail(@RequestBody java.util.Map<String,String> request) {
        verifyCitizenEmailUseCase.verify(request.get("token"));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/email-verify/resend")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> resendVerification(@Valid @RequestBody PasswordResetRequestDto request) {
        registerCitizenUseCase.resend(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/refresh")
    @PreAuthorize("permitAll()")
    public ResponseEntity<AccessTokenResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshCookie,
            HttpServletRequest httpRequest) {
        AuthTokens tokens = refreshTokenUseCase.refresh(refreshCookie, clientIp(httpRequest),
                httpRequest.getHeader(HttpHeaders.USER_AGENT));
        return withRefreshCookie(tokens).body(new AccessTokenResponse(tokens.accessToken()));
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logout(@CookieValue(name = REFRESH_COOKIE_NAME, required = false) String refreshCookie) {
        logoutUseCase.logout(CurrentUser.requireUserId(), refreshCookie);
        ResponseCookie cleared = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/api/auth").maxAge(0).build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cleared.toString()).build();
    }

    @PostMapping("/mfa/enroll")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MfaEnrollResponse> enrollMfa() {
        EnrollMfaUseCase.EnrollmentResult result = enrollMfaUseCase.enroll(CurrentUser.requireUserId());
        String base64Png = Base64.getEncoder().encodeToString(result.qrCodePng());
        return ResponseEntity.ok(new MfaEnrollResponse(result.secret(), base64Png));
    }

    @PostMapping("/mfa/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AccessTokenResponse> verifyMfa(@Valid @RequestBody MfaVerifyRequest request, HttpServletRequest httpRequest) {
        AuthTokens tokens = verifyMfaUseCase.verify(CurrentUser.requireUserId(), request.code(),
                clientIp(httpRequest), httpRequest.getHeader(HttpHeaders.USER_AGENT));
        return withRefreshCookie(tokens).body(new AccessTokenResponse(tokens.accessToken()));
    }

    @PostMapping("/password-reset/request")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody PasswordResetRequestDto request) {
        requestPasswordResetUseCase.requestReset(request.email());
        return ResponseEntity.accepted().build(); // always 202, regardless of whether the account exists
    }

    @PostMapping("/password-reset/confirm")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> confirmPasswordReset(@Valid @RequestBody PasswordResetConfirmDto request) {
        confirmPasswordResetUseCase.confirm(request.token(), request.newPassword());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sessions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<SessionResponse>> listSessions() {
        UUID userId = CurrentUser.requireUserId();
        List<SessionResponse> sessions = sessionRepository.findByUserIdAndRevokedAtIsNull(userId).stream()
                .map(s -> new SessionResponse(s.getId(), s.getIssuedAt(), s.getExpiresAt(), s.getIpAddress(), s.getUserAgent()))
                .toList();
        return ResponseEntity.ok(sessions);
    }

    @DeleteMapping("/sessions/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> revokeSession(@PathVariable UUID id) {
        UserSession session = sessionRepository.findById(id).orElse(null);
        if (session == null) {
            return ResponseEntity.noContent().build();
        }
        if (!session.getUserId().equals(CurrentUser.requireUserId())) {
            throw new ForbiddenException("You do not have permission to revoke this session.");
        }
        logoutUseCase.revokeSession(id);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity.BodyBuilder withRefreshCookie(AuthTokens tokens) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, tokens.refreshToken())
                .httpOnly(true)
                .secure(cookieSecure) // HTTPS production, configurable HTTP in local development
                .sameSite("Strict")
                .path("/api/auth")
                .maxAge(Duration.between(java.time.Instant.now(), tokens.refreshExpiresAt()))
                .build();
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private String clientIp(HttpServletRequest request) {
        // Header is overwritten by trusted ingress only; production has no direct backend port.
        // For general installs, prefer the actual peer address to untrusted XFF.
        return request.getRemoteAddr();
    }
}
