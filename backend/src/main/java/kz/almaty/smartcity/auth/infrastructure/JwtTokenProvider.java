package kz.almaty.smartcity.auth.infrastructure;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import kz.almaty.smartcity.shared.config.AppSecurityProperties;
import kz.almaty.smartcity.shared.security.Role;
import kz.almaty.smartcity.shared.security.UserPrincipal;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Set;
import java.util.UUID;

/**
 * Issues and validates RS256-signed access tokens. Claims deliberately carry only
 * opaque identifiers (user id, role, department id) — never email, phone, or name
 * (SR-JWT-02: no PII in claims).
 */
@Component
public class JwtTokenProvider {

    private static final String ISSUER = "smart-almaty";
    private static final String AUDIENCE = "smart-almaty-api";
    private final RsaKeyProvider keys;
    private final AppSecurityProperties properties;

    public JwtTokenProvider(RsaKeyProvider keys, AppSecurityProperties properties) {
        this.keys = keys;
        this.properties = properties;
    }

    public String generateAccessToken(UserPrincipal principal, UUID sessionId) {
        Instant now = Instant.now();
        Instant expiry = principal.getRole() == Role.CITIZEN
                ? now.plus(properties.getJwt().getAccessTokenTtlMinutesCitizen(), ChronoUnit.MINUTES)
                : now.plus(properties.getJwt().getAccessTokenTtlMinutesStaff(), ChronoUnit.MINUTES);

        var builder = Jwts.builder()
                .header().type("at+jwt").keyId(keys.keyId()).and()
                .issuer(ISSUER).audience().add(AUDIENCE).and()
                .subject(principal.getUserId().toString())
                .claim("role", principal.getRole().name())
                .claim("sid", sessionId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry));

        if (principal.getDepartmentId() != null) {
            builder.claim("deptId", principal.getDepartmentId().toString());
        }
        if (principal.isMfaPending()) {
            // Deliberately present only when true, keeping the token minimal in the
            // common case; JwtTokenProvider#parsePrincipal treats absence as false.
            builder.claim("mfaPending", true);
        }

        return builder.signWith(keys.getPrivateKey(), Jwts.SIG.RS256).compact();
    }

    public Claims parseAndValidate(String token) throws JwtException {
        return Jwts.parser()
                .keyLocator(header -> {
                    var key = keys.verificationKey(header instanceof io.jsonwebtoken.ProtectedHeader p ? p.getKeyId() : null);
                    if (key == null) throw new io.jsonwebtoken.security.SecurityException("Unknown signing key.");
                    return key;
                })
                .requireIssuer(ISSUER).requireAudience(AUDIENCE)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public UserPrincipal parsePrincipal(String token) {
        Claims claims = parseAndValidate(token);
        UUID userId = UUID.fromString(claims.getSubject());
        Role role = Role.valueOf(claims.get("role", String.class));
        String deptIdRaw = claims.get("deptId", String.class);
        UUID deptId = deptIdRaw != null ? UUID.fromString(deptIdRaw) : null;
        boolean mfaPending = Boolean.TRUE.equals(claims.get("mfaPending", Boolean.class));
        // Supplementary (fine-grained) permissions are intentionally not embedded in the
        // token to keep it small and revocation-friendly; role-level @PreAuthorize checks
        // cover this pass. Loading per-request supplementary grants is Phase 4 scope.
        return new UserPrincipal(userId, null, role, deptId, Set.of(), true, mfaPending);
    }
}
