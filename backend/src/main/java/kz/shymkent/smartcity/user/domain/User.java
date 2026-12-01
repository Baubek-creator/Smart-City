package kz.shymkent.smartcity.user.domain;

import jakarta.persistence.*;
import kz.shymkent.smartcity.shared.security.Role;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Maps to {@code identity.users}. The single authentication/identity aggregate root for
 * both staff and citizens (BR-USR-02: exactly one primary {@link Role} per user;
 * supplementary, fine-grained permissions are tracked separately in
 * {@code identity.user_supplementary_permissions}, not modeled as additional roles).
 */
@Entity
@Table(name = "users", schema = "identity")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(unique = true)
    private String phone;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_type", nullable = false, updatable = false)
    private UserType userType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UserStatus status = UserStatus.PENDING_ACTIVATION;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled = false;

    @Column(name = "mfa_secret")
    private String mfaSecret;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @Column(name = "preferred_language", nullable = false)
    private String preferredLanguage = "kk";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected User() {
        // JPA
    }

    public User(String email, String phone, String passwordHash, UserType userType, Role role) {
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.userType = userType;
        this.role = role;
    }

    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }

    public void registerFailedLogin(int maxAttempts, int lockoutMinutes) {
        this.failedLoginAttempts++;
        if (this.failedLoginAttempts >= maxAttempts) {
            this.lockedUntil = Instant.now().plusSeconds(lockoutMinutes * 60L);
        }
    }

    public void registerSuccessfulLogin() {
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
    }

    public void activate() {
        this.status = UserStatus.ACTIVE;
    }

    public void confirmEmail() {
        if (status != UserStatus.PENDING_ACTIVATION) {
            throw new kz.shymkent.smartcity.shared.exception.ValidationException("Invalid or expired verification link.");
        }
        this.status = UserStatus.ACTIVE;
    }

    public void resetMfa() {
        this.mfaEnabled = false;
        this.mfaSecret = null;
    }

    public void deactivate() {
        this.status = UserStatus.INACTIVE;
    }

    public void upgradePasswordHash(String hash) {
        this.passwordHash = hash;
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
    }

    /** Step 1 of enrollment: stash the generated secret but do NOT flip mfaEnabled yet —
     *  see {@link #confirmMfaEnrollment()}. Keeps a botched enrollment from ever locking
     *  a staff member out (BR-AUTH-01). */
    public void setPendingMfaSecret(String secret) {
        this.mfaSecret = secret;
    }

    /** Step 2: called only after the user has proven, by submitting a valid TOTP code,
     *  that the secret was captured correctly by their authenticator app. */
    public void confirmMfaEnrollment() {
        this.mfaEnabled = true;
    }

    // --- getters (no public setters beyond the intention-revealing methods above) ---
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
    public UserType getUserType() { return userType; }
    public Role getRole() { return role; }
    public UserStatus getStatus() { return status; }
    public boolean isMfaEnabled() { return mfaEnabled; }
    public String getMfaSecret() { return mfaSecret; }
    public int getFailedLoginAttempts() { return failedLoginAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public String getPreferredLanguage() { return preferredLanguage; }
    public void setPreferredLanguage(String preferredLanguage) { this.preferredLanguage = preferredLanguage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
