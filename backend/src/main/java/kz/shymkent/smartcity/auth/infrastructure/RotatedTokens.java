package kz.shymkent.smartcity.auth.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/** Refresh tokens already exchanged for a newer one. Reuse right after the exchange is a second tab; later it is theft. */
@Component
public class RotatedTokens {

    public static final Duration GRACE = Duration.ofSeconds(15);

    public record Rotated(UUID sessionId, boolean withinGrace) {}

    private final JdbcTemplate jdbc;

    public RotatedTokens(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void remember(String hash, UUID sessionId) {
        jdbc.update("INSERT INTO identity.rotated_refresh_tokens(token_hash, session_id) VALUES (?, ?)", hash, sessionId);
    }

    public Optional<Rotated> find(String hash) {
        return jdbc.query("""
                SELECT session_id, rotated_at > clock_timestamp() - ? * interval '1 second'
                FROM identity.rotated_refresh_tokens WHERE token_hash = ?
                """, (rs, i) -> new Rotated(rs.getObject(1, UUID.class), rs.getBoolean(2)), GRACE.toSeconds(), hash)
                .stream().findFirst();
    }

    @Scheduled(fixedDelay = 3_600_000)
    public void expire() {
        jdbc.update("DELETE FROM identity.rotated_refresh_tokens WHERE rotated_at < now() - interval '31 days'");
    }
}
