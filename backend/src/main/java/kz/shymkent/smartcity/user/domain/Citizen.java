package kz.shymkent.smartcity.user.domain;

import jakarta.persistence.*;

import java.util.UUID;

/** Maps to {@code identity.citizens} — the citizen-only profile extension of {@link User}. */
@Entity
@Table(name = "citizens", schema = "identity")
public class Citizen {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "notify_email", nullable = false)
    private boolean notifyEmail = true;

    @Column(name = "notify_sms", nullable = false)
    private boolean notifySms = false;

    protected Citizen() {
    }

    public Citizen(User user, String fullName) {
        this.user = user;
        this.fullName = fullName;
    }

    public UUID getUserId() { return userId; }
    public User getUser() { return user; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public boolean isNotifyEmail() { return notifyEmail; }
    public void setNotifyEmail(boolean notifyEmail) { this.notifyEmail = notifyEmail; }
    public boolean isNotifySms() { return notifySms; }
    public void setNotifySms(boolean notifySms) { this.notifySms = notifySms; }
}
