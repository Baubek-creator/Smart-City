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
    private final kz.shymkent.smartcity.shared.config.AppRateLimitProperties limits;
    private final RequestBudget budget;
    private final kz.shymkent.smartcity.shared.security.ClientAddress address;
    private final kz.shymkent.smartcity.audit.infrastructure.SecurityAudit audit;
    private final com.github.benmanes.caffeine.cache.Cache<String, java.util.concurrent.atomic.AtomicInteger> general =
            com.github.benmanes.caffeine.cache.Caffeine.newBuilder().maximumSize(50_000)
                    .expireAfterWrite(java.time.Duration.ofMinutes(1)).build();
    public LoginRateLimitFilter(RequestBudget budget, kz.shymkent.smartcity.shared.config.AppRateLimitProperties limits,
                                kz.shymkent.smartcity.shared.security.ClientAddress address,
                                kz.shymkent.smartcity.audit.infrastructure.SecurityAudit audit) {
        this.limits = limits;
        this.address = address;
        this.audit = audit;
        this.budget = budget;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/api/")) {
            var who = SecurityContextHolder.getContext().getAuthentication();
            boolean known = who != null && who.getPrincipal() instanceof UserPrincipal;
            String key = known ? ((UserPrincipal) who.getPrincipal()).getUserId().toString() : clientIp(request);
            int used = general.get(key, k -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
            int allowedNow = known ? limits.account() : limits.address();
            if (used > allowedNow) {
                refuse(request, response, used == allowedNow + 1);
                return;
            }
        }
        Integer capacity = "POST".equals(request.getMethod()) ? limits.posts().get(path) : null;
        if ("POST".equals(request.getMethod()) && path.matches("/api/fleet/vehicles/[0-9a-fA-F-]{36}/positions")) capacity = limits.positions();
        if ("POST".equals(request.getMethod()) && path.matches("/api/complaints/[0-9a-fA-F-]{36}/attachments")) capacity = limits.attachments();
        if ("GET".equals(request.getMethod()) && path.startsWith("/api/complaints/track/")) capacity = limits.track();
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
            boolean allowed = budget.consume(route, "ip:" + clientIp(request), submission ? limits.complaintsPerIp() : capacity);
            if (allowed && submission) {
                String identity = account == null ? "anonymous:" + clientIp(request) : "account:" + account.getUserId();
                allowed = budget.consume(route, identity, capacity);
            }
            if (!allowed) {
                refuse(request, response, true);
                return;
            }
        }
        chain.doFilter(request, response);
    }
    private String clientIp(HttpServletRequest request) {
        return address.of(request);
    }

    private void refuse(HttpServletRequest request, HttpServletResponse response, boolean record) throws IOException {
        // One record per identity and minute: a flood must not fill the audit log.
        if (record) audit.refused("RATE_LIMITED", request.getMethod(), request.getRequestURI());
        response.setStatus(429);
        response.setHeader("Retry-After", "60");
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"errorCode\":\"RATE_LIMITED\",\"message\":\"Too many requests.\"}");
    }
}
