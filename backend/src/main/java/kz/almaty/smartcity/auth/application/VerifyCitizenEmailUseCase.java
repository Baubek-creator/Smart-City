package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.infrastructure.*;
import kz.almaty.smartcity.shared.exception.ValidationException;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VerifyCitizenEmailUseCase {
    private final EmailVerificationTokenRepository tokens;
    private final RefreshTokenGenerator generator;
    private final UserRepository users;
    public VerifyCitizenEmailUseCase(EmailVerificationTokenRepository tokens,
                                     RefreshTokenGenerator generator, UserRepository users) {
        this.tokens=tokens;this.generator=generator;this.users=users;
    }
    @Transactional
    public void verify(String raw) {
        if(raw==null || raw.length()>256 || raw.length()<32)
            throw new ValidationException("Invalid or expired verification link.");
        var token=tokens.findByTokenHash(generator.hash(raw)).filter(EmailVerificationToken::isValid)
                .orElseThrow(() -> new ValidationException("Invalid or expired verification link."));
        var user=users.findById(token.getUserId()).orElseThrow(() -> new ValidationException("User not found."));
        user.confirmEmail();token.markUsed();
    }
}
