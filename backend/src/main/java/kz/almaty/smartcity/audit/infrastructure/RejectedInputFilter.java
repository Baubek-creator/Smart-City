package kz.almaty.smartcity.audit.infrastructure;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Records every API request refused for its input (ASVS 16.3.3): invalid fields, malformed
 * JSON, wrong types, too large or unsupported bodies. Only the method and path are stored,
 * never the submitted values.
 */
@Component
public class RejectedInputFilter extends OncePerRequestFilter {

    private static final Set<Integer> REJECTED = Set.of(400, 413, 415, 422);
    private final SecurityAudit audit;

    public RejectedInputFilter(SecurityAudit audit) {
        this.audit = audit;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            chain.doFilter(request, response);
        } finally {
            if (REJECTED.contains(response.getStatus())) {
                audit.refused("INPUT_REJECTED", request.getMethod(), request.getRequestURI());
            }
        }
    }
}
