package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.infrastructure.TotpService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** RFC 6238, 5.2: a one-time code is accepted once, even by parallel requests. */
@Component
public class TotpGuard {

    private final TotpService totp;
    private final JdbcTemplate jdbc;

    public TotpGuard(TotpService totp, JdbcTemplate jdbc) {
        this.totp = totp;
        this.jdbc = jdbc;
    }

    public boolean consume(UUID userId, String secret, String code) {
        var step = totp.matchingStep(secret, code);
        return step.isPresent() && jdbc.update("""
                UPDATE identity.users SET last_totp_step = ?
                WHERE id = ? AND (last_totp_step IS NULL OR last_totp_step < ?)
                """, step.getAsLong(), userId, step.getAsLong()) == 1;
    }
}
