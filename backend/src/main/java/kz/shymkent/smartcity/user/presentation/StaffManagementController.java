package kz.shymkent.smartcity.user.presentation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import kz.shymkent.smartcity.auth.domain.PasswordPolicy;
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

    public StaffManagementController(UserRepository users, StaffProfileRepository profiles,
            DepartmentRepository departments, PasswordEncoder passwords, JdbcTemplate jdbc) {
        this.users = users;
        this.profiles = profiles;
        this.departments = departments;
        this.passwords = passwords;
        this.jdbc = jdbc;
    }

    public record CreateStaff(@NotBlank @Email @Size(max=254) String email,
            @NotBlank @Size(max=200) String fullName, @NotBlank @Size(max=72) String password,
            @NotNull Role role, UUID departmentId, @NotBlank @Size(max=200) String orderReference) {}

    @PostMapping
    @PreAuthorize("hasAnyRole('SYSTEM_ADMINISTRATOR','DEPARTMENT_HEAD')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public UUID create(@Valid @RequestBody CreateStaff request) {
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
        PasswordPolicy.validate(request.password());
        if (users.existsByEmail(email)) throw new ValidationException("Email already registered.");
        var user = new User(email, null, passwords.encode(request.password()), UserType.STAFF, request.role());
        user.activate();
        users.save(user);
        profiles.save(new StaffProfile(user, request.fullName().trim(), department, null, actor.getUserId()));
        jdbc.update("INSERT INTO audit.audit_log(actor_user_id,action,target_type,target_id,details) VALUES(?,?,?,?,?)",
                actor.getUserId(), "STAFF_ACCOUNT_CREATED", "USER", user.getId(),
                request.role() + " " + department + " " + request.orderReference().trim());
        return user.getId();
    }
}
