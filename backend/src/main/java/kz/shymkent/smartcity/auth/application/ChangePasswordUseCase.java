package kz.shymkent.smartcity.auth.application;

import kz.shymkent.smartcity.auth.domain.PasswordPolicy;
import kz.shymkent.smartcity.notification.application.SecurityNotice;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ChangePasswordUseCase {

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final SessionEnder sessions;
    private final ApplicationEventPublisher events;

    public ChangePasswordUseCase(UserRepository users, PasswordEncoder passwords, SessionEnder sessions, ApplicationEventPublisher events) {
        this.users = users;
        this.passwords = passwords;
        this.sessions = sessions;
        this.events = events;
    }

    /** Re-authentication for sensitive actions: knowing the session is not enough. */
    @Transactional(readOnly = true)
    public void requirePassword(UUID userId, String password) {
        check(users.findById(userId).orElseThrow(), password);
    }

    @Transactional
    public void change(UUID userId, UUID sessionId, String current, String next) {
        User user = users.findById(userId).orElseThrow();
        check(user, current);
        PasswordPolicy.validate(next, user.getEmail());
        user.changePassword(passwords.encode(next));
        users.saveAndFlush(user);
        sessions.endAll(userId, sessionId);
        events.publishEvent(new SecurityNotice(userId, "PASSWORD"));
    }

    private void check(User user, String password) {
        if (password == null || password.length() > PasswordPolicy.MAX_LENGTH || !passwords.matches(password, user.getPasswordHash())) {
            throw new ValidationException("The current password is wrong.");
        }
    }
}
