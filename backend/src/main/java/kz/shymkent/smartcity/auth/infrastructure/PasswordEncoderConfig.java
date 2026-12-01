package kz.shymkent.smartcity.auth.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordEncoderConfig {

    /**
     * Argon2id, per-user salt handled internally by the encoder (SR-AUTH-02).
     * Parameters follow Spring Security's own current recommended defaults
     * (saltLength=16, hashLength=32, parallelism=1, memory=19MB, iterations=2).
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new Argon2PasswordEncoder(16, 32, 1, 19_456, 2); // OWASP minimum; older hashes are upgraded at sign-in
    }
}
