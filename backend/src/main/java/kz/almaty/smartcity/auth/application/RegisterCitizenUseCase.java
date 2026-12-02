package kz.almaty.smartcity.auth.application;

import kz.almaty.smartcity.auth.domain.PasswordPolicy;
import kz.almaty.smartcity.auth.domain.event.AuthAuditEvent;
import kz.almaty.smartcity.shared.event.DomainEventPublisher;
import kz.almaty.smartcity.shared.exception.ConflictException;
import kz.almaty.smartcity.shared.security.Role;
import kz.almaty.smartcity.user.domain.Citizen;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.domain.UserType;
import kz.almaty.smartcity.user.infrastructure.CitizenRepository;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import kz.almaty.smartcity.auth.infrastructure.EmailVerificationToken;
import kz.almaty.smartcity.auth.infrastructure.EmailVerificationTokenRepository;
import kz.almaty.smartcity.auth.infrastructure.RefreshTokenGenerator;
import kz.almaty.smartcity.notification.application.SendEmailVerificationMail;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Citizen self-registration (BR-USR namespace rules: email/phone unique within the
 *  citizen namespace, BR-USR-05). Staff accounts are never created through this path —
 *  they are invited (Phase 4, UserManagement module). */
@Service
public class RegisterCitizenUseCase {

    private kz.almaty.smartcity.auth.infrastructure.BreachedPasswords breached;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void breachedPasswords(kz.almaty.smartcity.auth.infrastructure.BreachedPasswords breached) {
        this.breached = breached;
    }


    private final UserRepository userRepository;
    private final CitizenRepository citizenRepository;
    private final PasswordEncoder passwordEncoder;
    private final DomainEventPublisher eventPublisher;
    private final boolean verificationRequired;
    private final EmailVerificationTokenRepository verificationTokens;
    private final RefreshTokenGenerator tokenGenerator;
    private final ApplicationEventPublisher appEvents;

    public RegisterCitizenUseCase(UserRepository userRepository, CitizenRepository citizenRepository,
                                   PasswordEncoder passwordEncoder, DomainEventPublisher eventPublisher,
                                   EmailVerificationTokenRepository verificationTokens,
                                   RefreshTokenGenerator tokenGenerator, ApplicationEventPublisher appEvents,
                                   @Value("${app.notification.email-verification-required:false}") boolean verificationRequired) {
        this.userRepository = userRepository;
        this.citizenRepository = citizenRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
        this.verificationTokens=verificationTokens;this.tokenGenerator=tokenGenerator;
        this.appEvents=appEvents;this.verificationRequired=verificationRequired;
    }

    @Transactional
    public UUID register(String rawEmail, String rawPhone, String rawPassword, String fullName, String preferredLanguage) {
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase();
        PasswordPolicy.validate(rawPassword, email, fullName);
        if (breached != null) breached.check(rawPassword);

        String phone = rawPhone == null || rawPhone.isBlank() ? null
                : new kz.almaty.smartcity.shared.valueobject.PhoneNumber(rawPhone).value();

        if (userRepository.existsByEmail(email)) {
            if (verificationRequired) {
                // Same answer as for a new address. A pending owner gets a fresh link.
                passwordEncoder.encode(rawPassword);
                resend(email);
                return UUID.randomUUID();
            }
            throw new ConflictException("An account with this email already exists.");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            if (verificationRequired) {
                passwordEncoder.encode(rawPassword);
                return UUID.randomUUID();
            }
            throw new ConflictException("An account with this phone number already exists.");
        }

        User user = new User(email, phone, passwordEncoder.encode(rawPassword), UserType.CITIZEN, Role.CITIZEN);
        if (!verificationRequired) user.activate(); // dev only; production activates on confirmed email
        if (preferredLanguage != null && !preferredLanguage.isBlank()) {
            user.setPreferredLanguage(preferredLanguage);
        }
        // JDBC audit records reference this actor before JPA commits the transaction.
        userRepository.saveAndFlush(user);

        citizenRepository.save(new Citizen(user, fullName));
        if (verificationRequired) {
            sendVerification(user);
        }

        eventPublisher.publish(AuthAuditEvent.registered(user.getId()));
        return user.getId();
    }

    @Transactional
    public void resend(String rawEmail) {
        userRepository.findByEmail(rawEmail == null ? "" : rawEmail.trim().toLowerCase())
                .filter(u -> u.getStatus() == kz.almaty.smartcity.user.domain.UserStatus.PENDING_ACTIVATION)
                .ifPresent(this::sendVerification);
    }

    private void sendVerification(User user) {
        String rawToken = tokenGenerator.generateRaw();
        verificationTokens.save(new EmailVerificationToken(user.getId(), tokenGenerator.hash(rawToken),
                Instant.now().plus(24, ChronoUnit.HOURS)));
        appEvents.publishEvent(new SendEmailVerificationMail(user.getEmail(), rawToken));
    }
}
