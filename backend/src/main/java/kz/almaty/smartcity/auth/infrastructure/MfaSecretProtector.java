package kz.almaty.smartcity.auth.infrastructure;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AES-256-GCM with separately managed keys; never commit an encryption key.
 *
 * <p>Crypto agility (ASVS 11.2.2): a value names the key it was encrypted with
 * ({@code enc:v2:<key id>:<nonce+ciphertext>}). Earlier keys stay usable for reading after a
 * rotation, and {@link #isCurrent(String)} tells a caller which values must be re-encrypted.
 * Values written before key ids existed ({@code enc:v1:}) are tried with every known key.
 */
@Component
public class MfaSecretProtector {

    private static final String V1 = "enc:v1:";
    private static final String V2 = "enc:v2:";
    private final byte[] key;
    private final String keyId;
    private final Map<String, byte[]> keys = new LinkedHashMap<>();
    private final boolean production;
    private final SecureRandom random = new SecureRandom();

    public MfaSecretProtector(String value, Environment env) {
        this(value, "", env);
    }

    @Autowired
    public MfaSecretProtector(@Value("${app.security.mfa.encryption-key:}") String value,
                              @Value("${app.security.mfa.previous-encryption-keys:}") String previous, Environment env) {
        production = env.acceptsProfiles(Profiles.of("prod"));
        key = value == null || value.isBlank() ? null : Base64.getDecoder().decode(value.trim());
        if (production && (key == null || key.length != 32))
            throw new IllegalStateException("Production requires a 32-byte base64 MFA_ENCRYPTION_KEY.");
        if (key != null && key.length != 32) throw new IllegalStateException("MFA_ENCRYPTION_KEY must be 32 bytes.");
        keyId = key == null ? null : idOf(key);
        if (key != null) keys.put(keyId, key);
        if (previous != null) {
            for (String encoded : previous.split(",")) {
                if (encoded.isBlank()) continue;
                byte[] old = Base64.getDecoder().decode(encoded.trim());
                if (old.length != 32) throw new IllegalStateException("MFA_ENCRYPTION_PREVIOUS_KEYS must hold 32-byte keys.");
                keys.putIfAbsent(idOf(old), old);
            }
        }
    }

    public String encrypt(String plain) {
        if (key == null) return plain; // local development ONLY
        try {
            byte[] nonce = new byte[12];
            random.nextBytes(nonce);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] encrypted = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] both = Arrays.copyOf(nonce, nonce.length + encrypted.length);
            System.arraycopy(encrypted, 0, both, nonce.length, encrypted.length);
            return V2 + keyId + ":" + Base64.getEncoder().encodeToString(both);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot protect MFA secret", e);
        }
    }

    public String decrypt(String stored) {
        if (stored == null) return null;
        if (stored.startsWith(V2)) {
            int colon = stored.indexOf(':', V2.length());
            byte[] k = colon < 0 ? null : keys.get(stored.substring(V2.length(), colon));
            if (k == null) throw new IllegalStateException("The key for this MFA secret is not configured.");
            return open(k, stored.substring(colon + 1));
        }
        if (stored.startsWith(V1)) {
            if (keys.isEmpty()) throw new IllegalStateException("Missing MFA secret encryption key");
            for (byte[] k : keys.values()) {
                try {
                    return open(k, stored.substring(V1.length()));
                } catch (IllegalStateException wrongKey) {
                    // try the next one
                }
            }
            throw new IllegalStateException("Cannot decrypt MFA secret");
        }
        if (production) throw new IllegalStateException("Legacy plaintext TOTP secret must be re-enrolled.");
        return stored;
    }

    /** True when the value is already encrypted with the current key (or nothing is encrypted at all). */
    public boolean isCurrent(String stored) {
        if (stored == null || key == null) return true;
        return stored.startsWith(V2 + keyId + ":");
    }

    private static String open(byte[] k, String encoded) {
        try {
            byte[] both = Base64.getDecoder().decode(encoded);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, Arrays.copyOfRange(both, 0, 12)));
            return new String(c.doFinal(both, 12, both.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decrypt MFA secret", e);
        }
    }

    private static String idOf(byte[] k) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(k)).substring(0, 12);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
