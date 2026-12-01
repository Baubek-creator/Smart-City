package kz.shymkent.smartcity.auth.infrastructure;

import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.exceptions.QrGenerationException;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.QrGenerator;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import kz.shymkent.smartcity.shared.config.AppSecurityProperties;
import kz.shymkent.smartcity.shared.exception.ApplicationException;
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
    private final CodeVerifier codeVerifier = new DefaultCodeVerifier(new DefaultCodeGenerator(), new SystemTimeProvider());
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

    public boolean verifyCode(String secret, String code) {
        return code != null && !code.isBlank() && codeVerifier.isValidCode(secret, code);
    }
}
