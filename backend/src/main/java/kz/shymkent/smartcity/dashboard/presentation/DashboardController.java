package kz.shymkent.smartcity.dashboard.presentation;

import kz.shymkent.smartcity.dashboard.application.DashboardSummary;
import kz.shymkent.smartcity.dashboard.application.GetDashboardSummaryUseCase;
import kz.shymkent.smartcity.shared.security.CurrentUser;
import kz.shymkent.smartcity.shared.security.Role;
import kz.shymkent.smartcity.shared.security.UserPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Mini-project #3 (Dashboard & Reports). Role-scoped per BR-DASH: department staff/heads
 *  see their own department; city executives and administrators see citywide. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final GetDashboardSummaryUseCase getDashboardSummaryUseCase;

    public DashboardController(GetDashboardSummaryUseCase getDashboardSummaryUseCase) {
        this.getDashboardSummaryUseCase = getDashboardSummaryUseCase;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public DashboardSummary summary() {
        UserPrincipal principal = CurrentUser.require();
        UUID scope = (principal.getRole() == Role.CITY_EXECUTIVE || principal.getRole() == Role.SYSTEM_ADMINISTRATOR)
                ? null
                : principal.requireDepartmentId();
        return getDashboardSummaryUseCase.get(scope);
    }
}
