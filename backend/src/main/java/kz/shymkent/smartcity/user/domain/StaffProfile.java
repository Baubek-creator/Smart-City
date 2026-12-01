package kz.shymkent.smartcity.user.domain;

import jakarta.persistence.*;

import java.util.UUID;

/** Maps to {@code identity.staff_profiles} — the staff-only profile extension of {@link User}. */
@Entity
@Table(name = "staff_profiles", schema = "identity")
public class StaffProfile {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    /** References {@code org.departments.id} (referencedata module) — kept as a plain
     *  UUID, not a JPA relationship, so this module never takes a compile-time
     *  dependency on the referencedata module's entities (module boundary rule). */
    @Column(name = "department_id")
    private UUID departmentId;

    @Column(name = "position")
    private String position;

    @Column(name = "invited_by")
    private UUID invitedBy;

    protected StaffProfile() {
    }

    public StaffProfile(User user, String fullName, UUID departmentId, String position, UUID invitedBy) {
        this.user = user;
        this.fullName = fullName;
        this.departmentId = departmentId;
        this.position = position;
        this.invitedBy = invitedBy;
    }

    public UUID getUserId() { return userId; }
    public User getUser() { return user; }
    public String getFullName() { return fullName; }
    public UUID getDepartmentId() { return departmentId; }
    public String getPosition() { return position; }
    public UUID getInvitedBy() { return invitedBy; }
}
