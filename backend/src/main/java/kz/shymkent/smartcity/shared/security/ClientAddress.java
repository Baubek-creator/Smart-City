package kz.shymkent.smartcity.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** One answer to "who is calling" for limits, sessions and the audit log. X-Real-IP is overwritten by nginx. */
@Component
public class ClientAddress {

    private final boolean behindTrustedProxy;

    public ClientAddress(@Value("${app.security.behind-trusted-proxy:false}") boolean behindTrustedProxy) {
        this.behindTrustedProxy = behindTrustedProxy;
    }

    public String of(HttpServletRequest request) {
        String real = behindTrustedProxy ? request.getHeader("X-Real-IP") : null;
        return real != null && real.matches("[0-9A-Fa-f:.]{3,45}") ? real : request.getRemoteAddr();
    }

    /** Null outside an HTTP request, for example in a scheduled job. */
    public String current() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? of(a.getRequest()) : null;
    }
}
