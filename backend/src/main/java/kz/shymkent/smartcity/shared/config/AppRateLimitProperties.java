package kz.shymkent.smartcity.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/** Requests per minute, overridable with APP_RATE_LIMIT_* environment variables. */
@ConfigurationProperties(prefix = "app.rate-limit")
public record AppRateLimitProperties(Integer login, Integer passwordReset, Integer register, Integer complaints,
                                     Integer complaintsPerIp, Integer chat, Integer refresh, Integer attachments,
                                     Integer track, Integer positions) {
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
    }

    private static Integer or(Integer value, int fallback) {
        return value == null || value < 1 ? fallback : value;
    }

    public Map<String, Integer> posts() {
        return Map.of("/api/auth/login", login, "/api/auth/password-reset/request", passwordReset,
                "/api/auth/register", register, "/api/complaints", complaints, "/api/ai/chat", chat,
                "/api/auth/refresh", refresh, "/api/auth/email-verify", 10, "/api/auth/email-verify/resend", 3,
                "/api/auth/password-reset/confirm", 8);
    }
}
