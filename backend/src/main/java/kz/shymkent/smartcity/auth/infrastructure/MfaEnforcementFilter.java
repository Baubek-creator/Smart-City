package kz.shymkent.smartcity.auth.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import kz.shymkent.smartcity.shared.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * BR-AUTH-01 enforcement point: a staff principal that has not yet completed MFA
 * enrollment (see {@link UserPrincipal#isMfaPending()}) may reach only
 * {@code /api/auth/**} (to finish enrollment or log out) — every other endpoint is
 * rejected here, before it ever reaches a controller. Runs immediately after
 * {@link JwtAuthenticationFilter}, which is what populates the principal this reads.
 */
@Component
public class MfaEnforcementFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal
                && principal.isMfaPending()
                && !request.getRequestURI().startsWith("/api/auth/")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(
                    "{\"errorCode\":\"MFA_SETUP_REQUIRED\",\"message\":\"Multi-factor authentication setup must be completed before continuing.\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
