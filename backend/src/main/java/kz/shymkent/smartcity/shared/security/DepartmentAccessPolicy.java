package kz.shymkent.smartcity.shared.security;

import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.user.domain.UserStatus;
import kz.shymkent.smartcity.user.infrastructure.StaffProfileRepository;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.stereotype.Component;
import java.util.UUID;

/** Enforced in application services, not only in controllers, to prevent IDOR across departments. */
@Component
public class DepartmentAccessPolicy {
    private final UserRepository users;
    private final StaffProfileRepository staff;
    public DepartmentAccessPolicy(UserRepository users, StaffProfileRepository staff) {
        this.users = users; this.staff = staff;
    }
    public void requireDepartment(UUID departmentId) {
        UserPrincipal actor = CurrentUser.require();
        if (actor.getRole() == Role.SYSTEM_ADMINISTRATOR || actor.getRole() == Role.CITY_EXECUTIVE) return;
        if (departmentId == null || actor.getDepartmentId() == null ||
                !departmentId.equals(actor.getDepartmentId()) || !actor.getRole().isStaffRole()) {
            throw new ForbiddenException("Resource is outside your department.");
        }
    }
    public void requireDepartmentHead(UUID departmentId) {
        UserPrincipal actor = CurrentUser.require();
        if (actor.getRole() == Role.SYSTEM_ADMINISTRATOR || actor.getRole() == Role.CITY_EXECUTIVE) return;
        if (actor.getRole() != Role.DEPARTMENT_HEAD || departmentId == null ||
                !departmentId.equals(actor.getDepartmentId())) {
            throw new ForbiddenException("You cannot manage this department.");
        }
    }
    public void requireActiveAssigneeInDepartment(UUID assigneeId, UUID departmentId) {
        boolean active = users.findById(assigneeId).filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .filter(u -> u.getRole() == Role.DEPARTMENT_STAFF).isPresent();
        boolean sameDepartment = staff.findById(assigneeId)
                .map(s -> departmentId.equals(s.getDepartmentId())).orElse(false);
        if (!active || !sameDepartment) throw new ForbiddenException("Assignee must be active and in the same department.");
    }
}
