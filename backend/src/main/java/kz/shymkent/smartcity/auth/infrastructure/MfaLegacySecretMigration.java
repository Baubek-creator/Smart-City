package kz.shymkent.smartcity.auth.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;

/** Encrypts historical plaintext secrets on first production startup without logging them. */
@Component
@Profile("prod")
public class MfaLegacySecretMigration implements ApplicationRunner {
    private static final Logger log=LoggerFactory.getLogger(MfaLegacySecretMigration.class);
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final MfaSecretProtector protector;
    public MfaLegacySecretMigration(JdbcTemplate jdbc,TransactionTemplate tx,MfaSecretProtector protector) {
        this.jdbc=jdbc;this.tx=tx;this.protector=protector;
    }
    @Override public void run(ApplicationArguments args) {
        Integer count=tx.execute(status -> {
            var secrets=jdbc.query(
                "SELECT id, mfa_secret FROM identity.users WHERE mfa_secret IS NOT NULL AND mfa_secret NOT LIKE 'enc:v1:%' FOR UPDATE",
                (rs,row)->new Legacy(UUID.fromString(rs.getString(1)),rs.getString(2)));
            for(var item:secrets) jdbc.update("UPDATE identity.users SET mfa_secret=? WHERE id=?",
                    protector.encrypt(item.secret()),item.id());
            return secrets.size();
        });
        if(count!=null && count>0) log.info("Migrated {} legacy MFA secrets to encrypted storage.",count);
    }
    private record Legacy(UUID id,String secret) {}
}
