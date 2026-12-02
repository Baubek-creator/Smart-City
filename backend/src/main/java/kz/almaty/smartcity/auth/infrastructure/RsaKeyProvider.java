package kz.almaty.smartcity.auth.infrastructure;

import kz.almaty.smartcity.shared.config.AppSecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.util.StringUtils;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Supplies the RSA key pair used to sign/verify access tokens (RS256).
 *
 * In production, {@code JWT_PRIVATE_KEY} / {@code JWT_PUBLIC_KEY} MUST be set
 * (base64-encoded PKCS8 / X509 DER, no PEM headers) so tokens stay valid across
 * restarts and across a multi-instance deployment. In local dev, if unset, a fresh
 * ephemeral key pair is generated at boot — convenient, but every restart invalidates
 * every previously issued token, which is expected and fine for local iteration.
 */
@Component
public class RsaKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(RsaKeyProvider.class);

    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    /** Current and earlier verification keys by key id (ASVS 11.2.2). */
    private final java.util.Map<String, PublicKey> verificationKeys = new java.util.HashMap<>();

    public RsaKeyProvider(AppSecurityProperties properties, Environment environment) {
        String priv = properties.getJwt().getPrivateKey();
        String pub = properties.getJwt().getPublicKey();
        try {
            if (StringUtils.hasText(priv) && StringUtils.hasText(pub)) {
                KeyFactory factory = KeyFactory.getInstance("RSA");
                this.privateKey = factory.generatePrivate(
                        new PKCS8EncodedKeySpec(Base64.getDecoder().decode(priv)));
                this.publicKey = factory.generatePublic(
                        new X509EncodedKeySpec(Base64.getDecoder().decode(pub)));
                if (((java.security.interfaces.RSAPublicKey) this.publicKey).getModulus().bitLength() < 3072
                        && environment.acceptsProfiles(Profiles.of("prod"))) {
                    throw new IllegalStateException("Production requires an RSA key of at least 3072 bits.");
                }
            } else {
                if (environment.acceptsProfiles(Profiles.of("prod"))) {
                    throw new IllegalStateException("Production requires BOTH JWT_PRIVATE_KEY and JWT_PUBLIC_KEY.");
                }
                log.warn("JWT_PRIVATE_KEY/JWT_PUBLIC_KEY not set — generating an EPHEMERAL RSA key pair. " +
                        "All issued tokens will be invalidated on restart. Do not run production like this.");
                KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
                generator.initialize(3072);
                KeyPair pair = generator.generateKeyPair();
                this.privateKey = pair.getPrivate();
                this.publicKey = pair.getPublic();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to initialize JWT signing keys.", e);
        }
        verificationKeys.put(keyIdOf(publicKey), publicKey);
        String previous = properties.getJwt().getPreviousPublicKeys();
        if (StringUtils.hasText(previous)) {
            for (String encoded : previous.split(",")) {
                if (encoded.isBlank()) continue;
                try {
                    PublicKey key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(encoded.trim())));
                    verificationKeys.put(keyIdOf(key), key);
                } catch (Exception e) {
                    throw new IllegalStateException("JWT_PREVIOUS_PUBLIC_KEYS contains an invalid key.", e);
                }
            }
        }
    }

    /** The verification key a token names in its header, or null. */
    public PublicKey verificationKey(String keyId) {
        return keyId == null ? null : verificationKeys.get(keyId);
    }

    /** Short public fingerprint, so a rotated key is visible in the token header. */
    public String keyId() {
        return keyIdOf(publicKey);
    }

    private static String keyIdOf(PublicKey key) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest(key.getEncoded())).substring(0, 16);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public PrivateKey getPrivateKey() {
        return privateKey;
    }

    public PublicKey getPublicKey() {
        return publicKey;
    }
}
