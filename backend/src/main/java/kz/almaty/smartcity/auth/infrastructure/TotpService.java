package kz.almaty.smartcity.auth.infrastructure;

import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.QrGenerator;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import kz.almaty.smartcity.shared.config.AppSecurityProperties;
import kz.almaty.smartcity.shared.exception.ApplicationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Owns TOTP secret generation, QR provisioning, and code verification for staff MFA
 * (BR-AUTH-01/02). This is the fully-owned replacement for Keycloak's built-in OTP —
 * same guarantee (RFC 6238 time-based one-time codes), no external identity product.
 */
@Service
public class TotpService {

    private final SecretGenerator secretGenerator = new DefaultSecretGenerator();
    private final QrGenerator qrGenerator = new ZxingPngQrGenerator();
    private final AppSecurityProperties properties;

    public TotpService(AppSecurityProperties properties) {
        this.properties = properties;
    }

    public String generateSecret() {
        return secretGenerator.generate();
    }

    public byte[] generateQrCodePng(String secret, String email) {
        QrData data = new QrData.Builder()
                .label(email)
                .secret(secret)
                .issuer(properties.getMfa().getIssuer())
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();
        try {
            return qrGenerator.generate(data);
        } catch (QrGenerationException e) {
            throw new ApplicationException("MFA_QR_GENERATION_FAILED", "Could not generate the MFA QR code.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * The 30-second step of a valid code, or empty. Only the current step counts, so a code lives
     * at most 30 seconds (ASVS 6.5.5). Callers must accept each step once.
     */
    public java.util.OptionalLong matchingStep(String secret, String code) {
        if (code == null || !code.matches("\\d{6}")) return java.util.OptionalLong.empty();
        long now = new SystemTimeProvider().getTime() / 30;
        try {
            return java.security.MessageDigest.isEqual(new DefaultCodeGenerator().generate(secret, now).getBytes(), code.getBytes())
                    ? java.util.OptionalLong.of(now) : java.util.OptionalLong.empty();
        } catch (dev.samstevens.totp.exceptions.CodeGenerationException e) {
            return java.util.OptionalLong.empty();
        }
    }

}
