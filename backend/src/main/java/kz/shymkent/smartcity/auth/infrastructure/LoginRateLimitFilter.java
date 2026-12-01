package kz.shymkent.smartcity.auth.infrastructure;

import kz.shymkent.smartcity.shared.security.UserPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

import java.util.Map;

/** Shared request budgets. Account identity comes from the verified security context. */
@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {
    private static final Map<String,Integer> PER_MINUTE = Map.of(
            "/api/auth/login", 8,
            "/api/auth/password-reset/request", 4,
            "/api/auth/register", 4,
            "/api/complaints", 6,
            "/api/ai/chat", 10,
            "/api/auth/refresh", 20,
            "/api/auth/email-verify", 10,
            "/api/auth/password-reset/confirm", 8);
    private final RequestBudget budget;
    /** Trust only nginx-overwritten X-Real-IP when backend is not directly exposed. */
    private final boolean behindTrustedProxy;
    public LoginRateLimitFilter(@Value("${app.security.behind-trusted-proxy:false}") boolean behindTrustedProxy, RequestBudget budget) {
        this.budget = budget;
        this.behindTrustedProxy = behindTrustedProxy;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        Integer capacity = "POST".equals(request.getMethod()) ? PER_MINUTE.get(path) : null;
        if ("POST".equals(request.getMethod()) && path.matches("/api/fleet/vehicles/[0-9a-fA-F-]{36}/positions")) capacity = 60;
        if ("POST".equals(request.getMethod()) && path.matches("/api/complaints/[0-9a-fA-F-]{36}/attachments")) capacity = 10;
        if ("GET".equals(request.getMethod()) && path.startsWith("/api/complaints/track/")) capacity = 15;
        if ("GET".equals(request.getMethod()) && path.startsWith("/api/ai/chat/")) capacity = 30;
        if (capacity != null) {
            String route = (path.contains("/positions") ? "/api/fleet/positions" :
                    path.contains("/attachments") ? "/api/complaints/attachments" :
                    path.startsWith("/api/complaints/track/") ? "/api/complaints/track" :
                    path.startsWith("/api/ai/chat/") ? "/api/ai/chat/history" : path);
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            UserPrincipal account = authentication != null && authentication.isAuthenticated()
                    && authentication.getPrincipal() instanceof UserPrincipal user ? user : null;
            boolean submission = "/api/complaints".equals(route);
            boolean allowed = budget.consume(route, "ip:" + clientIp(request), submission ? 60 : capacity);
            if (allowed && submission) {
                String identity = account == null ? "anonymous:" + clientIp(request) : "account:" + account.getUserId();
                allowed = budget.consume(route, identity, capacity);
            }
            if (!allowed) {
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType("application/json");
                response.getWriter().write("{\"errorCode\":\"RATE_LIMITED\",\"message\":\"Too many requests.\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
    private String clientIp(HttpServletRequest request) {
        if (behindTrustedProxy) {
            String actual = request.getHeader("X-Real-IP");
            // Reject the request if no trusted proxy marker is available; never fall back
            // to untrusted X-Forwarded-For or a guessed address.
            if (actual != null && actual.matches("[0-9A-Fa-f:.]{3,45}")) return actual;
        }
        return request.getRemoteAddr();
    }
}
