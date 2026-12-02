package kz.almaty.smartcity.auth.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;

/**
 * On production start: encrypts historical plaintext secrets, and re-encrypts secrets written
 * with an earlier key once MFA_ENCRYPTION_KEY has been rotated (ASVS 11.2.2). Never logs a secret.
 */
@Component
@Profile("prod")
public class MfaLegacySecretMigration implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(MfaLegacySecretMigration.class);
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final MfaSecretProtector protector;

    public MfaLegacySecretMigration(JdbcTemplate jdbc, TransactionTemplate tx, MfaSecretProtector protector) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.protector = protector;
    }

    @Override
    public void run(ApplicationArguments args) {
        Integer count = tx.execute(status -> {
            var stored = jdbc.query("SELECT id, mfa_secret FROM identity.users WHERE mfa_secret IS NOT NULL FOR UPDATE",
                    (rs, row) -> new Stored(UUID.fromString(rs.getString(1)), rs.getString(2)));
            int changed = 0;
            for (var item : stored) {
                if (protector.isCurrent(item.secret())) continue;
                String plain = item.secret().startsWith("enc:") ? protector.decrypt(item.secret()) : item.secret();
                jdbc.update("UPDATE identity.users SET mfa_secret=? WHERE id=?", protector.encrypt(plain), item.id());
                changed++;
            }
            return changed;
        });
        if (count != null && count > 0) log.info("Re-encrypted {} MFA secrets with the current key.", count);
    }

    private record Stored(UUID id, String secret) {}
}
