package kz.shymkent.smartcity.user.presentation;

import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.shared.security.*;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StaffManagementControllerTest {
    final UUID roads = UUID.randomUUID();
    final StaffManagementController controller = new StaffManagementController(null,null,null,null,null,null,null,null,null);

    @BeforeEach void signInAsHead() {
        var head = new UserPrincipal(UUID.randomUUID(),"head@example.invalid",Role.DEPARTMENT_HEAD,roads,Set.of(),true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(head,null,head.getAuthorities()));
    }
    @AfterEach void logout() { SecurityContextHolder.clearContext(); }
    void expectDenied(Role role, UUID department) {
        var request = new StaffManagementController.CreateStaff("staff@example.invalid","Example",
                role,department,"Test order");
        assertThrows(ForbiddenException.class, () -> controller.create(request));
    }
    @Test void headCannotProvisionAnotherDepartment() { expectDenied(Role.DEPARTMENT_STAFF,UUID.randomUUID()); }
    @Test void headCannotProvisionPrivilegedRoles() {
        for (Role role : Role.values()) if (role != Role.DEPARTMENT_STAFF) expectDenied(role,roads);
    }
}
