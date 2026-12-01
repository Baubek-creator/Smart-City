package kz.shymkent.smartcity.auth.infrastructure;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import kz.shymkent.smartcity.shared.security.UserPrincipal;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import kz.shymkent.smartcity.user.infrastructure.StaffProfileRepository;
import kz.shymkent.smartcity.user.domain.UserStatus;
import kz.shymkent.smartcity.shared.security.Role;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/** Validates the {@code Authorization: Bearer <token>} header on every request and, if
 *  valid, populates the {@code SecurityContext} so downstream {@code @PreAuthorize}
 *  checks have something to evaluate. Absence or invalidity of the header simply leaves
 *  the context empty — {@code anyRequest().authenticated()} in {@code SecurityConfig}
 *  is what actually rejects the request. */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository users;
    private final StaffProfileRepository staff;
    private final SessionRepository sessions;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, UserRepository users, StaffProfileRepository staff, SessionRepository sessions) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.users = users;
        this.staff = staff;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            try {
                UserPrincipal claims = jwtTokenProvider.parsePrincipal(token);
                String sid = jwtTokenProvider.parseAndValidate(token).get("sid", String.class);
                var session = sid == null ? null : sessions.findById(java.util.UUID.fromString(sid)).orElse(null);
                var user = users.findById(claims.getUserId()).orElse(null);
                if (user == null || user.getStatus() != UserStatus.ACTIVE || session == null ||
                        (user.getRole().isStaffRole() && user.isMfaEnabled() && !session.isMfaVerified()) ||
                        !session.isActive() || !session.getUserId().equals(claims.getUserId())) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }
                var department = staff.findById(user.getId()).map(p -> p.getDepartmentId()).orElse(null);
                UserPrincipal principal = new UserPrincipal(user.getId(), user.getEmail(), user.getRole(),
                        department, Set.of(), true, claims.isMfaPending() || (user.getRole().isStaffRole() && !user.isMfaEnabled()));
                var authToken = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authToken);
                request.setAttribute("sessionId", session.getId());
            } catch (JwtException | IllegalArgumentException ex) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
