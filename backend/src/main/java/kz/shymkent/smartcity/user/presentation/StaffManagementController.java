package kz.shymkent.smartcity.user.presentation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import kz.shymkent.smartcity.referencedata.infrastructure.DepartmentRepository;
import kz.shymkent.smartcity.shared.exception.*;
import kz.shymkent.smartcity.shared.security.*;
import kz.shymkent.smartcity.user.domain.*;
import kz.shymkent.smartcity.user.infrastructure.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/users/staff")
public class StaffManagementController {
    private final UserRepository users;
    private final StaffProfileRepository profiles;
    private final DepartmentRepository departments;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;
    private final kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator tokens;
    private final kz.shymkent.smartcity.auth.infrastructure.PasswordResetTokenRepository invitations;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final org.springframework.core.env.Environment environment;

    public StaffManagementController(UserRepository users, StaffProfileRepository profiles,
            DepartmentRepository departments, PasswordEncoder passwords, JdbcTemplate jdbc,
            kz.shymkent.smartcity.auth.infrastructure.RefreshTokenGenerator tokens,
            kz.shymkent.smartcity.auth.infrastructure.PasswordResetTokenRepository invitations,
            org.springframework.context.ApplicationEventPublisher events, org.springframework.core.env.Environment environment) {
        this.tokens = tokens;
        this.invitations = invitations;
        this.events = events;
        this.environment = environment;
        this.users = users;
        this.profiles = profiles;
        this.departments = departments;
        this.passwords = passwords;
        this.jdbc = jdbc;
    }

    public record CreateStaff(@NotBlank @Email @Size(max=254) String email,
            @NotBlank @Size(max=200) String fullName, @NotNull Role role, UUID departmentId, @NotBlank @Size(max=200) String orderReference) {}

    /** The token is returned only in the dev profile, where no mail server is required. */
    public record Created(UUID userId, String developmentToken) {}

    @PostMapping
    @PreAuthorize("hasAnyRole('SYSTEM_ADMINISTRATOR','DEPARTMENT_HEAD')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Created create(@Valid @RequestBody CreateStaff request) {
        var actor = CurrentUser.require();
        var department = request.departmentId();
        if (actor.getRole() == Role.DEPARTMENT_HEAD) {
            var own = actor.requireDepartmentId();
            if (request.role() != Role.DEPARTMENT_STAFF || (department != null && !own.equals(department)))
                throw new ForbiddenException("Only staff in your own department can be added.");
            department = own;
        }
        if (request.role() != Role.DEPARTMENT_HEAD && request.role() != Role.DEPARTMENT_STAFF)
            throw new ForbiddenException("Only departmental accounts can be provisioned here.");
        if (department == null || !departments.existsById(department))
            throw new ValidationException("Select an existing department.");
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw new ValidationException("Email already registered.");
        var user = new User(email, null, passwords.encode(tokens.generateRaw()), UserType.STAFF, request.role());
        users.saveAndFlush(user);
        profiles.saveAndFlush(new StaffProfile(user, request.fullName().trim(), department, null, actor.getUserId()));
        jdbc.update("INSERT INTO audit.audit_log(actor_user_id,action,target_type,target_id,details) VALUES(?,?,?,?,?)",
                actor.getUserId(), "STAFF_ACCOUNT_CREATED", "USER", user.getId(),
                request.role() + " " + department + " " + request.orderReference().trim());
        // Nobody but the employee ever knows the password: they choose it through a one-time link.
        String raw = tokens.generateRaw();
        invitations.save(kz.shymkent.smartcity.auth.infrastructure.PasswordResetToken.invitation(user.getId(), tokens.hash(raw),
                java.time.Instant.now().plus(java.time.Duration.ofHours(72))));
        events.publishEvent(new kz.shymkent.smartcity.notification.application.SendInvitationMail(email, raw));
        boolean dev = environment.acceptsProfiles(org.springframework.core.env.Profiles.of("dev"));
        return new Created(user.getId(), dev ? raw : null);
    }
}
