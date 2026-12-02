package kz.almaty.smartcity.admin.application;

import kz.almaty.smartcity.auth.domain.PasswordPolicy;
import kz.almaty.smartcity.shared.security.Role;
import kz.almaty.smartcity.user.domain.StaffProfile;
import kz.almaty.smartcity.user.domain.User;
import kz.almaty.smartcity.user.domain.UserType;
import kz.almaty.smartcity.user.infrastructure.StaffProfileRepository;
import kz.almaty.smartcity.user.infrastructure.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first administrator of an empty installation. Does nothing once any administrator exists. */
@Component
@Profile("prod")
@ConditionalOnExpression("!'${BOOTSTRAP_ADMIN_EMAIL:}'.isBlank()")
public class BootstrapAdministrator implements ApplicationRunner {

    private kz.almaty.smartcity.auth.infrastructure.BreachedPasswords breached;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void breachedPasswords(kz.almaty.smartcity.auth.infrastructure.BreachedPasswords breached) {
        this.breached = breached;
    }


    private static final Logger log = LoggerFactory.getLogger(BootstrapAdministrator.class);
    private final UserRepository users;
    private final StaffProfileRepository profiles;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;
    private final String email;
    private final String password;

    public BootstrapAdministrator(UserRepository users, StaffProfileRepository profiles, PasswordEncoder passwords,
                                  JdbcTemplate jdbc, @Value("${BOOTSTRAP_ADMIN_EMAIL}") String email,
                                  @Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String password) {
        this.users = users;
        this.profiles = profiles;
        this.passwords = passwords;
        this.jdbc = jdbc;
        this.email = email.trim().toLowerCase(java.util.Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!jdbc.queryForList("SELECT 1 FROM identity.users WHERE role = 'SYSTEM_ADMINISTRATOR' LIMIT 1").isEmpty()) return;
        PasswordPolicy.validate(password);
        if (breached != null) breached.check(password);
        User admin = new User(email, null, passwords.encode(password), UserType.STAFF, Role.SYSTEM_ADMINISTRATOR);
        admin.activate();
        users.save(admin);
        profiles.save(new StaffProfile(admin, "System Administrator", null, null, null));
        log.info("First administrator created. Remove BOOTSTRAP_ADMIN_* and sign in to set up MFA.");
    }
}
