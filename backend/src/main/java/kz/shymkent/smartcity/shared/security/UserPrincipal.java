package kz.shymkent.smartcity.shared.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The authenticated principal attached to every request's {@code SecurityContext} after
 * JWT validation. {@code #departmentId} is what expressions like
 * {@code #departmentId == authentication.principal.departmentId} in
 * {@code @PreAuthorize} read from (see roadmap Phase 3, backend task 6).
 */
public class UserPrincipal implements UserDetails {

    private final UUID userId;
    private final String email;
    private final Role role;
    private final UUID departmentId;
    private final Set<String> supplementaryPermissions;
    private final boolean enabled;
    private final boolean mfaPending;

    public UserPrincipal(UUID userId, String email, Role role, UUID departmentId,
                          Set<String> supplementaryPermissions, boolean enabled) {
        this(userId, email, role, departmentId, supplementaryPermissions, enabled, false);
    }

    public UserPrincipal(UUID userId, String email, Role role, UUID departmentId,
                          Set<String> supplementaryPermissions, boolean enabled, boolean mfaPending) {
        this.userId = userId;
        this.email = email;
        this.role = role;
        this.departmentId = departmentId;
        this.supplementaryPermissions = supplementaryPermissions;
        this.enabled = enabled;
        this.mfaPending = mfaPending;
    }

    /** True only for staff who passed their password check but have not yet completed
     *  mandatory MFA enrollment (BR-AUTH-01). While true, {@code MfaEnforcementFilter}
     *  rejects every request outside {@code /api/auth/**}. */
    public boolean isMfaPending() {
        return mfaPending;
    }

    public UUID getUserId() {
        return userId;
    }

    public Role getRole() {
        return role;
    }

    public UUID requireDepartmentId() {
        if (departmentId == null) {
            throw new kz.shymkent.smartcity.shared.exception.ForbiddenException("Department assignment required.");
        }
        return departmentId;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public Set<String> getSupplementaryPermissions() {
        return supplementaryPermissions;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<SimpleGrantedAuthority> authorities = new java.util.ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        supplementaryPermissions.forEach(p -> authorities.add(new SimpleGrantedAuthority("PERM_" + p)));
        return authorities;
    }

    @Override
    public String getPassword() {
        return null; // never held on the principal after authentication
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return enabled;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
