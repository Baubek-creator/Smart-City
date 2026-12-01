package kz.shymkent.smartcity.user.presentation;

import kz.shymkent.smartcity.shared.security.CurrentUser;
import kz.shymkent.smartcity.shared.security.Role;
import kz.shymkent.smartcity.shared.security.UserPrincipal;
import kz.shymkent.smartcity.user.application.GetCurrentUserProfileUseCase;
import kz.shymkent.smartcity.user.application.ListStaffUseCase;
import kz.shymkent.smartcity.user.application.StaffDirectoryEntry;
import kz.shymkent.smartcity.user.application.UserProfile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Deliberately minimal for this pass: {@code GET /me} (which both the frontend's
 * layout-selection logic (CitizenLayout vs. StaffLayout) and every other "who am I"
 * need) plus one small read-only addition, {@code GET /staff} (see
 * {@link ListStaffUseCase}'s javadoc for why). Full staff lifecycle management
 * (list/create/deactivate/supplementary permissions — roadmap Phase 4) beyond that is
 * intentionally not implemented yet; see CONTINUATION.md.
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final GetCurrentUserProfileUseCase getCurrentUserProfileUseCase;
    private final ListStaffUseCase listStaffUseCase;

    public UserController(GetCurrentUserProfileUseCase getCurrentUserProfileUseCase, ListStaffUseCase listStaffUseCase) {
        this.getCurrentUserProfileUseCase = getCurrentUserProfileUseCase;
        this.listStaffUseCase = listStaffUseCase;
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public UserProfile me() {
        return getCurrentUserProfileUseCase.get(CurrentUser.requireUserId());
    }

    @GetMapping("/staff")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public List<StaffDirectoryEntry> staff(@RequestParam(required = false) UUID departmentId) {
        UserPrincipal principal = CurrentUser.require();
        // City-wide roles may query any department; department-scoped roles always get
        // their own department regardless of what they pass, same scoping convention as
        // ComplaintController.queue / TaskController.queue.
        UUID scope = (principal.getRole() == Role.CITY_EXECUTIVE || principal.getRole() == Role.SYSTEM_ADMINISTRATOR) && departmentId != null
                ? departmentId
                : principal.getDepartmentId();
        return scope == null ? List.of() : listStaffUseCase.byDepartment(scope);
    }
}
