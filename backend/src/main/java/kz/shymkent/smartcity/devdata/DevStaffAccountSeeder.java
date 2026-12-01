package kz.shymkent.smartcity.devdata;

import kz.shymkent.smartcity.referencedata.domain.Department;
import kz.shymkent.smartcity.referencedata.infrastructure.DepartmentRepository;
import kz.shymkent.smartcity.shared.security.Role;
import kz.shymkent.smartcity.user.domain.StaffProfile;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.domain.UserType;
import kz.shymkent.smartcity.user.infrastructure.StaffProfileRepository;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Without this, a fresh database has zero staff accounts and Phase 4 (staff invitation
 * flow) is explicitly "Not started" -- meaning none of the 6 staff-facing mini-projects
 * (complaint queue, tasks, dashboard, GIS internal view, fleet monitoring, appointment
 * slot management) could be logged into at all. Seeds one account per role instead.
 *
 * <p>Each seeded account still goes through the real MFA enrollment flow on first login
 * (BR-AUTH-01) -- this does not bypass that, it only solves "there is no staff account
 * to log in with in the first place." {@code @Profile("dev")}: never runs in prod, same
 * as {@code DevComplaintHistorySeeder}.
 */
@Component
@Profile("dev")
public class DevStaffAccountSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevStaffAccountSeeder.class);
    private static final String ADMIN_EMAIL = "admin@smartshymkent.kz";

    private final UserRepository userRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public DevStaffAccountSeeder(UserRepository userRepository, StaffProfileRepository staffProfileRepository,
                                  DepartmentRepository departmentRepository, PasswordEncoder passwordEncoder,
                                  @org.springframework.beans.factory.annotation.Value("${app.dev.staff-password:}") String configured) {
        boolean generated = configured.isBlank();
        this.password = generated ? "Dev-" + UUID.randomUUID() + "-A1" : configured;
        if (generated) log.warn("DEV_STAFF_PASSWORD is not set. Password for demo accounts created now: {}", password);
        this.userRepository = userRepository;
        this.staffProfileRepository = staffProfileRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {

        UUID roadsDept = departmentRepository.findByCode("ROADS").map(Department::getId).orElse(null);
        UUID utilitiesDept = departmentRepository.findByCode("UTILITIES").map(Department::getId).orElse(null);

        seedStaff(ADMIN_EMAIL, Role.SYSTEM_ADMINISTRATOR, "System Administrator", null, "Administrator");
        seedStaff("executive@smartshymkent.kz", Role.CITY_EXECUTIVE, "City Executive", null, "City Executive");
        seedStaff("roads.head@smartshymkent.kz", Role.DEPARTMENT_HEAD, "Roads Department Head", roadsDept, "Department Head");
        seedStaff("roads.staff@smartshymkent.kz", Role.DEPARTMENT_STAFF, "Roads Department Staff", roadsDept, "Staff");
        seedStaff("utilities.staff@smartshymkent.kz", Role.DEPARTMENT_STAFF, "Utilities Department Staff", utilitiesDept, "Staff");
        seedStaff("gis.analyst@smartshymkent.kz", Role.GIS_ANALYST, "GIS Analyst", null, "GIS Analyst");
        seedStaff("kb.curator@smartshymkent.kz", Role.KNOWLEDGE_CURATOR, "Knowledge Curator", null, "Knowledge Curator");

        for (String code : new String[]{"UTILITIES", "LANDSCAPING", "EDUCATION"}) {
            UUID department = departmentRepository.findByCode(code).map(Department::getId).orElse(null);
            String prefix = code.toLowerCase(java.util.Locale.ROOT);
            seedStaff(prefix + ".head@smartshymkent.kz", Role.DEPARTMENT_HEAD, code + " Head", department, "Department Head");
            seedStaff(prefix + ".staff@smartshymkent.kz", Role.DEPARTMENT_STAFF, code + " Staff", department, "Staff");
        }
    }

    private void seedStaff(String email, Role role, String fullName, UUID departmentId, String position) {
        if (userRepository.existsByEmail(email)) return;
        User user = new User(email, null, passwordEncoder.encode(password), UserType.STAFF, role);
        user.activate();
        userRepository.save(user);
        staffProfileRepository.save(new StaffProfile(user, fullName, departmentId, position, null));
    }
}
