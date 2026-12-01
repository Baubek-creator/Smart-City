package kz.shymkent.smartcity.notification.infrastructure;

import kz.shymkent.smartcity.auth.infrastructure.MfaSecretProtector;
import kz.shymkent.smartcity.complaint.domain.event.ComplaintStatusChangedEvent;
import kz.shymkent.smartcity.notification.application.SendEmailVerificationMail;
import kz.shymkent.smartcity.notification.application.SendPasswordResetMail;
import kz.shymkent.smartcity.user.infrastructure.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@ConditionalOnProperty(name="app.notification.email-enabled", havingValue="true")
public class SmtpNotificationListener {
    private final JdbcTemplate jdbc;
    private final MfaSecretProtector protector;
    private final UserRepository users;
    private final String publicUrl;

    public SmtpNotificationListener(JdbcTemplate jdbc, MfaSecretProtector protector, UserRepository users,
                                   @Value("${app.notification.public-url}") String publicUrl) {
        this.jdbc = jdbc;
        this.protector = protector;
        this.users = users;
        this.publicUrl = publicUrl;
    }

    private void enqueue(String recipient, String subject, int lifetimeMinutes, String body) {
        jdbc.update("""
                INSERT INTO notify.mail_outbox(recipient,subject,body,expires_at)
                VALUES (?,?,?,now() + ? * interval '1 minute')
                """, protector.encrypt(recipient), subject, protector.encrypt(body), lifetimeMinutes);
    }

    @TransactionalEventListener(phase=TransactionPhase.BEFORE_COMMIT)
    public void onReset(SendPasswordResetMail event) {
        enqueue(event.recipient(), "Smart Shymkent — Password reset", 30,
                "Open this password reset link (valid for 30 minutes): " + publicUrl +
                "/auth/reset-password?token=" + event.token());
    }
    @TransactionalEventListener(phase=TransactionPhase.BEFORE_COMMIT)
    public void onVerifyEmail(SendEmailVerificationMail event) {
        enqueue(event.recipient(), "Smart Shymkent — Verify your email", 1440,
                "Verify your email (valid for 24 hours): " + publicUrl +
                "/auth/verify-email?token=" + event.token());
    }
    @TransactionalEventListener(phase=TransactionPhase.BEFORE_COMMIT)
    public void onStatus(ComplaintStatusChangedEvent event) {
        if (event.citizenId()==null) return;
        users.findById(event.citizenId()).ifPresent(user -> enqueue(user.getEmail(),
                "Smart Shymkent — Complaint status", 10080,
                "Complaint " + event.referenceNumber() + " status: " + event.toStatus()));
    }
}
