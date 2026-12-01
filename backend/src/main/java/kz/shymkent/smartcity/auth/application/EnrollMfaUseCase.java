package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.infrastructure.TotpService;
import kz.shymkent.smartcity.auth.infrastructure.MfaSecretProtector;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Step 1 of MFA enrollment: generate a secret + QR, but do NOT enable MFA yet —
 *  {@link VerifyMfaUseCase} enables it only after the user proves they can generate a
 *  valid code, so a botched enrollment can never lock a staff member out (BR-AUTH-01). */
@Service
public class EnrollMfaUseCase {

    private final UserRepository userRepository;
    private final TotpService totpService;
    private final MfaSecretProtector protector;

    public EnrollMfaUseCase(UserRepository userRepository, TotpService totpService, MfaSecretProtector protector) {
        this.userRepository = userRepository;
        this.totpService = totpService;
        this.protector = protector;
    }

    public record EnrollmentResult(String secret, byte[] qrCodePng) {}

    @Transactional
    public EnrollmentResult enroll(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResourceNotFoundException("User not found."));
        // Replacing a working authenticator is an administrator action, never a side effect of one token.
        if (user.isMfaEnabled()) {
            throw new kz.shymkent.smartcity.shared.exception.ConflictException("MFA is already enabled.");
        }
        String secret = totpService.generateSecret();
        // Secret is stored immediately (pending) so VerifyMfaUseCase can check against it;
        // mfaEnabled flips to true only on successful verification.
        user.setPendingMfaSecret(protector.encrypt(secret));
        userRepository.save(user);
        byte[] qr = totpService.generateQrCodePng(secret, user.getEmail());
        return new EnrollmentResult(secret, qr);
    }
}
