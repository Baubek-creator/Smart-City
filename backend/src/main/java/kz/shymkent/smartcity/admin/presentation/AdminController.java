package kz.shymkent.smartcity.admin.presentation;

import kz.shymkent.smartcity.shared.dto.PageResponse;
import kz.shymkent.smartcity.shared.security.CurrentUser;
import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.user.domain.User;
import kz.shymkent.smartcity.user.domain.UserStatus;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SYSTEM_ADMINISTRATOR')")
public class AdminController {
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    public AdminController(UserRepository users,JdbcTemplate jdbc) {this.users=users;this.jdbc=jdbc;}
    public record UserRow(UUID id,String email,String role,String status) {
        public static UserRow from(User u) {
            return new UserRow(u.getId(),u.getEmail(),u.getRole().name(),u.getStatus().name());
        }
    }
    @GetMapping("/users")
    @Transactional(readOnly=true)
    public PageResponse<UserRow> users(@RequestParam(defaultValue="0") int page,
                                       @RequestParam(defaultValue="20") int size) {
        return PageResponse.of(users.findAll(PageRequest.of(Math.max(0,page), Math.max(1,Math.min(100,size)), org.springframework.data.domain.Sort.by("id"))), UserRow::from);
    }
    @PatchMapping("/users/{id}/status")
    @Transactional
    public ResponseEntity<Void> status(@PathVariable UUID id,@RequestBody Map<String,String> request) {
        if(CurrentUser.requireUserId().equals(id)) throw new ForbiddenException("Cannot change your own status.");
        User u=users.findById(id).orElseThrow(()->new ResourceNotFoundException("User not found."));
        String action=request.get("status");
        if("ACTIVE".equals(action)) u.activate();
        else if("INACTIVE".equals(action)) u.deactivate();
        else throw new kz.shymkent.smartcity.shared.exception.ValidationException("Status must be ACTIVE or INACTIVE.");
        jdbc.update("INSERT INTO audit.audit_log (actor_user_id,action,target_type,target_id,details) VALUES (?, ?, ?, ?, ?)",
                CurrentUser.requireUserId(), "ADMIN_USER_STATUS", "USER", id, action);
        return ResponseEntity.noContent().build();
    }
    @PostMapping("/users/{id}/reset-mfa")
    @Transactional
    public ResponseEntity<Void> resetMfa(@PathVariable UUID id) {
        if (CurrentUser.requireUserId().equals(id)) throw new ForbiddenException("Cannot reset your own MFA.");
        users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found.")).resetMfa();
        jdbc.update("UPDATE identity.sessions SET revoked_at = now() WHERE user_id = ? AND revoked_at IS NULL", id);
        jdbc.update("INSERT INTO audit.audit_log (actor_user_id,action,target_type,target_id) VALUES (?, ?, ?, ?)",
                CurrentUser.requireUserId(), "ADMIN_MFA_RESET", "USER", id);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/audit")
    public List<Map<String,Object>> audit() {
        return jdbc.queryForList("SELECT id, actor_user_id, action, target_type, target_id, occurred_at " +
                "FROM audit.audit_log ORDER BY occurred_at DESC LIMIT 100");
    }
}
