package kz.shymkent.smartcity.shared.security;

import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.user.infrastructure.StaffProfileRepository;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Set;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DepartmentAccessPolicyTest {
    private final UserRepository users = mock(UserRepository.class);
    private final StaffProfileRepository staff = mock(StaffProfileRepository.class);
    private final DepartmentAccessPolicy access = new DepartmentAccessPolicy(users, staff);
    private final UUID own = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    void as(Role role, UUID departmentId) {
        UserPrincipal p = new UserPrincipal(UUID.randomUUID(), "test@example.invalid", role,
                departmentId, Set.of(), true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }
    @AfterEach void cleanContext() { SecurityContextHolder.clearContext(); }
    @Test void departmentStaffCannotReadOtherDepartments() {
        as(Role.DEPARTMENT_STAFF, own);
        assertDoesNotThrow(() -> access.requireDepartment(own));
        assertThrows(ForbiddenException.class, () -> access.requireDepartment(other));
        assertThrows(ForbiddenException.class, () -> access.requireDepartment(null));
    }
    @Test void departmentHeadCannotReassignAnotherDepartmentsComplaint() {
        as(Role.DEPARTMENT_HEAD, own);
        assertDoesNotThrow(() -> access.requireDepartmentHead(own));
        assertThrows(ForbiddenException.class, () -> access.requireDepartmentHead(other));
    }
    @Test void ordinaryStaffCannotReassignEvenInOwnDepartment() {
        as(Role.DEPARTMENT_STAFF, own);
        assertThrows(ForbiddenException.class, () -> access.requireDepartmentHead(own));
    }
    @Test void cityExecutiveMayViewOtherDepartments() {
        as(Role.CITY_EXECUTIVE, own);
        assertDoesNotThrow(() -> access.requireDepartment(other));
    }
    @Test void administratorCanManageOtherDepartments() {
        as(Role.SYSTEM_ADMINISTRATOR, null);
        assertDoesNotThrow(() -> access.requireDepartmentHead(other));
    }
}
