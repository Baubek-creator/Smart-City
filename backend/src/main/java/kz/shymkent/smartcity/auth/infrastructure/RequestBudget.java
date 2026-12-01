package kz.shymkent.smartcity.auth.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RequestBudget {
    private final JdbcTemplate jdbc;

    public RequestBudget(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean consume(String route, String identity, int capacity) {
        return consume(route, identity, capacity, 1);
    }

    public boolean consume(String route, String identity, int capacity, int minutes) {
        String key;
        try {
            key = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest((route + "|" + identity).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        return jdbc.update("""
                INSERT INTO config.request_budget AS b (key, expires_at, hits)
                VALUES (?, now() + ? * interval '1 minute', 1)
                ON CONFLICT (key) DO UPDATE SET
                    hits = CASE WHEN b.expires_at <= now() THEN 1 ELSE b.hits + 1 END,
                    expires_at = CASE WHEN b.expires_at <= now() THEN excluded.expires_at ELSE b.expires_at END
                WHERE b.expires_at <= now() OR b.hits < ?
                """, key, minutes, capacity) == 1;
    }

    @Scheduled(fixedDelay = 60000)
    public void expire() {
        jdbc.update("DELETE FROM config.request_budget WHERE expires_at < now() - interval '1 minute'");
    }
}
