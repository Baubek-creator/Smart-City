package kz.shymkent.smartcity.auth.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SessionEnder {

    private final JdbcTemplate jdbc;

    public SessionEnder(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void end(UUID sessionId) {
        if (sessionId != null) jdbc.update("UPDATE identity.sessions SET revoked_at = now() WHERE id = ? AND revoked_at IS NULL", sessionId);
    }

    public void endByRefreshHash(String hash) {
        jdbc.update("UPDATE identity.sessions SET revoked_at = now() WHERE refresh_token_hash = ? AND revoked_at IS NULL", hash);
    }

    public void endAll(UUID userId, UUID except) {
        jdbc.update("UPDATE identity.sessions SET revoked_at = now() WHERE user_id = ? AND revoked_at IS NULL AND id IS DISTINCT FROM CAST(? AS uuid)",
                userId, except);
    }

    public boolean isUnseenDevice(UUID userId, String userAgent) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT count(*) > 0 AND count(*) FILTER (WHERE user_agent = ?) = 0 FROM identity.sessions WHERE user_id = ?
                """, Boolean.class, userAgent, userId));
    }
}
