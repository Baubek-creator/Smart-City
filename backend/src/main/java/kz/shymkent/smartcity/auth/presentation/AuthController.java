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

    private final kz.shymkent.smartcity.auth.application.ChangePasswordUseCase changePassword;
    private final kz.shymkent.smartcity.auth.application.SessionEnder sessionEnder;
    private final kz.shymkent.smartcity.auth.infrastructure.RequestBudget budget;
    private final kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator tokens;
    private final kz.shymkent.smartcity.shared.security.ClientAddress address;
    private final kz.shymkent.smartcity.audit.infrastructure.SecurityAudit audit;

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
                           LogoutUseCase logoutUseCase, SessionRepository sessionRepository, VerifyCitizenEmailUseCase verifyCitizenEmailUseCase,
                           kz.shymkent.smartcity.auth.application.ChangePasswordUseCase changePassword,
                           kz.shymkent.smartcity.auth.application.SessionEnder sessionEnder,
                           kz.shymkent.smartcity.auth.infrastructure.RequestBudget budget,
                           kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator tokens,
                           kz.shymkent.smartcity.shared.security.ClientAddress address,
                           kz.shymkent.smartcity.audit.infrastructure.SecurityAudit audit) {
        this.changePassword = changePassword;
        this.sessionEnder = sessionEnder;
        this.budget = budget;
        this.tokens = tokens;
        this.address = address;
        this.audit = audit;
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
        // Guessing is slowed for the pair first, so one attacker cannot shut the owner out. The wide limit stops botnets.
        String email = request.email().trim().toLowerCase(java.util.Locale.ROOT);
        if (!budget.consume("login-pair", email + "|" + clientIp(httpRequest), 10, 15) || !budget.consume("login-account", email, 100, 15)) {
            audit.refused("LOGIN_THROTTLED", "POST", "/api/auth/login");
            throw new kz.shymkent.smartcity.shared.exception.ApplicationException("RATE_LIMITED", "Too many attempts. Try again in 15 minutes.",
                    org.springframework.http.HttpStatus.TOO_MANY_REQUESTS);
        }
        LoginResult result = loginUseCase.login(request.email(), request.password(), request.mfaCode(),
                clientIp(httpRequest), httpRequest.getHeader(HttpHeaders.USER_AGENT));

        if (result.status() == LoginResult.Status.MFA_REQUIRED) {
            return ResponseEntity.ok(new LoginResponse("MFA_REQUIRED", result.userId(), null));
        }

        String previous = refreshCookie(httpRequest);
        if (previous != null) sessionEnder.endByRefreshHash(tokens.hash(previous));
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
        long started = System.nanoTime();
        registerCitizenUseCase.resend(request.email());
        evenOut(started);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/refresh")
    @PreAuthorize("permitAll()")
    public ResponseEntity<AccessTokenResponse> refresh(
            HttpServletRequest httpRequest) {
        AuthTokens tokens = refreshTokenUseCase.refresh(refreshCookie(httpRequest), clientIp(httpRequest),
                httpRequest.getHeader(HttpHeaders.USER_AGENT));
        return withRefreshCookie(tokens).body(new AccessTokenResponse(tokens.accessToken()));
    }

    @PostMapping("/logout")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
        // The session in the access token ends even when the cookie is missing.
        sessionEnder.end(sessionId(httpRequest));
        logoutUseCase.logout(CurrentUser.requireUserId(), refreshCookie(httpRequest));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .header("Clear-Site-Data", "\"cache\", \"storage\"").build();
    }

    public record ChangePassword(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String currentPassword,
                                 @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String newPassword) {}
    public record Confirm(@jakarta.validation.constraints.Size(max = 128) String password) {}

    @PostMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody ChangePassword request, HttpServletRequest httpRequest) {
        if (CurrentUser.require().isMfaPending()) throw new ForbiddenException("Complete MFA setup first.");
        changePassword.change(CurrentUser.requireUserId(), sessionId(httpRequest), request.currentPassword(), request.newPassword());
        audit.record("PASSWORD_CHANGED", "user", CurrentUser.requireUserId(), null);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/mfa/enroll")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<MfaEnrollResponse> enrollMfa(@Valid @RequestBody(required = false) Confirm request) {
        // Right after the password check staff are in the mandatory setup. Everyone else confirms the password again.
        if (!CurrentUser.require().isMfaPending()) changePassword.requirePassword(CurrentUser.requireUserId(), request == null ? null : request.password());
        EnrollMfaUseCase.EnrollmentResult result = enrollMfaUseCase.enroll(CurrentUser.requireUserId());
        String base64Png = Base64.getEncoder().encodeToString(result.qrCodePng());
        return ResponseEntity.ok(new MfaEnrollResponse(result.secret(), base64Png));
    }

    @PostMapping("/mfa/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AccessTokenResponse> verifyMfa(@Valid @RequestBody MfaVerifyRequest request, HttpServletRequest httpRequest) {
        AuthTokens tokens = verifyMfaUseCase.verify(CurrentUser.requireUserId(), request.code(),
                clientIp(httpRequest), httpRequest.getHeader(HttpHeaders.USER_AGENT));
        sessionEnder.end(sessionId(httpRequest));
        return withRefreshCookie(tokens).body(new AccessTokenResponse(tokens.accessToken()));
    }

    @PostMapping("/password-reset/request")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> requestPasswordReset(@Valid @RequestBody PasswordResetRequestDto request) {
        long started = System.nanoTime();
        requestPasswordResetUseCase.requestReset(request.email());
        evenOut(started);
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

    @PostMapping("/sessions/{id}/revoke")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> revokeSession(@PathVariable UUID id, @Valid @RequestBody Confirm request) {
        changePassword.requirePassword(CurrentUser.requireUserId(), request.password());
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
        return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE, cookie(tokens.refreshToken(),
                Duration.between(java.time.Instant.now(), tokens.refreshExpiresAt())).toString());
    }

    private String clientIp(HttpServletRequest request) {
        return address.of(request);
    }

    /** The __Host- prefix needs HTTPS, so plain local development uses a plain name. */
    private String cookieName() {
        return cookieSecure ? "__Host-refresh_token" : "refresh_token";
    }

    private ResponseCookie cookie(String value, Duration age) {
        return ResponseCookie.from(cookieName(), value).httpOnly(true).secure(cookieSecure).sameSite("Strict").path("/").maxAge(age).build();
    }

    private String refreshCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (var c : request.getCookies()) if (c.getName().equals(cookieName()) && !c.getValue().isBlank()) return c.getValue();
        return null;
    }

    private static UUID sessionId(HttpServletRequest request) {
        return (UUID) request.getAttribute("sessionId");
    }

    /** Known and unknown addresses answer after the same time. */
    private static void evenOut(long started) {
        long left = 200 - (System.nanoTime() - started) / 1_000_000;
        try {
            if (left > 0) Thread.sleep(left);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
