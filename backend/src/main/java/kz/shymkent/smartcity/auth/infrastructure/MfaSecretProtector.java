package kz.shymkent.smartcity.auth.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/** AES-256-GCM with a separately managed secret key; never commit the encryption key. */
@Component
public class MfaSecretProtector {
    private final byte[] key;
    private final boolean production;
    private final SecureRandom random = new SecureRandom();
    public MfaSecretProtector(@Value("${app.security.mfa.encryption-key:}") String value, Environment env) {
        production = env.acceptsProfiles(Profiles.of("prod"));
        key = value == null || value.isBlank() ? null : Base64.getDecoder().decode(value);
        if (production && (key == null || key.length != 32))
            throw new IllegalStateException("Production requires a 32-byte base64 MFA_ENCRYPTION_KEY.");
        if (key != null && key.length != 32) throw new IllegalStateException("MFA_ENCRYPTION_KEY must be 32 bytes.");
    }
    public String encrypt(String plain) {
        if (key == null) return plain; // local development ONLY
        try {
            byte[] nonce = new byte[12]; random.nextBytes(nonce);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key,"AES"), new GCMParameterSpec(128,nonce));
            byte[] encrypted = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] both = Arrays.copyOf(nonce, nonce.length+encrypted.length);
            System.arraycopy(encrypted,0,both,nonce.length,encrypted.length);
            return "enc:v1:"+Base64.getEncoder().encodeToString(both);
        } catch (Exception e) { throw new IllegalStateException("Cannot protect MFA secret", e); }
    }
    public String decrypt(String stored) {
        if (stored == null) return null;
        if (!stored.startsWith("enc:v1:")) {
            if (production) throw new IllegalStateException("Legacy plaintext TOTP secret must be re-enrolled.");
            return stored;
        }
        if (key == null) throw new IllegalStateException("Missing MFA secret encryption key");
        try {
            byte[] both = Base64.getDecoder().decode(stored.substring(7));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key,"AES"),
                    new GCMParameterSpec(128, Arrays.copyOfRange(both,0,12)));
            return new String(c.doFinal(both,12,both.length-12), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new IllegalStateException("Cannot decrypt MFA secret", e); }
    }
}
