package kz.shymkent.smartcity.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/** Requests per minute, overridable with APP_RATE_LIMIT_* environment variables. */
@ConfigurationProperties(prefix = "app.rate-limit")
public record AppRateLimitProperties(Integer login, Integer passwordReset, Integer register, Integer complaints,
                                     Integer complaintsPerIp, Integer chat, Integer refresh, Integer attachments,
                                     Integer track, Integer positions, Integer account, Integer address) {
    public AppRateLimitProperties {
        login = or(login, 8);
        passwordReset = or(passwordReset, 4);
        register = or(register, 4);
        complaints = or(complaints, 6);
        complaintsPerIp = or(complaintsPerIp, 60);
        chat = or(chat, 10);
        refresh = or(refresh, 60);
        attachments = or(attachments, 10);
        track = or(track, 15);
        positions = or(positions, 60);
        account = or(account, 240);
        address = or(address, 1200);
    }

    private static Integer or(Integer value, int fallback) {
        return value == null || value < 1 ? fallback : value;
    }

    public Map<String, Integer> posts() {
        return Map.ofEntries(Map.entry("/api/auth/login", login), Map.entry("/api/auth/password-reset/request", passwordReset),
                Map.entry("/api/auth/register", register), Map.entry("/api/complaints", complaints), Map.entry("/api/ai/chat", chat),
                Map.entry("/api/auth/refresh", refresh), Map.entry("/api/auth/email-verify", 10), Map.entry("/api/auth/email-verify/resend", 3),
                Map.entry("/api/auth/password-reset/confirm", 8), Map.entry("/api/security/csp-report", 20), Map.entry("/api/auth/password", 5),
                Map.entry("/api/auth/mfa/enroll", 10), Map.entry("/api/auth/mfa/verify", 10));
    }
}
