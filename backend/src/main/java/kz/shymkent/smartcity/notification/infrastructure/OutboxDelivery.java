package kz.shymkent.smartcity.notification.infrastructure;

import java.util.UUID;
import kz.shymkent.smartcity.auth.infrastructure.MfaSecretProtector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name="app.notification.email-enabled", havingValue="true")
public class OutboxDelivery {
    private static final Logger log = LoggerFactory.getLogger(OutboxDelivery.class);
    private final JdbcTemplate jdbc;
    private final MfaSecretProtector protector;
    private final JavaMailSender sender;
    private final String from;

    public OutboxDelivery(JdbcTemplate jdbc, MfaSecretProtector protector, JavaMailSender sender,
                          @Value("${app.notification.from}") String from) {
        this.jdbc = jdbc;
        this.protector = protector;
        this.sender = sender;
        this.from = from;
    }
    private record Pending(UUID id, String recipient, String subject, String body) {}

    @Transactional
    @Scheduled(fixedDelay=500)
    public void deliver() {
        int expired = jdbc.update("DELETE FROM notify.mail_outbox WHERE expires_at <= now()");
        if (expired > 0) log.warn("Expired {} undelivered mail items", expired);
        var pending = jdbc.query("""
                SELECT id,recipient,subject,body FROM notify.mail_outbox
                WHERE retry_at <= now() AND expires_at > now()
                ORDER BY retry_at LIMIT 1 FOR UPDATE SKIP LOCKED
                """, (r,i) -> new Pending(r.getObject(1, UUID.class), r.getString(2), r.getString(3), r.getString(4)));
        for (var item : pending) {
            var mail = new SimpleMailMessage();
            mail.setFrom(from);
            mail.setTo(protector.decrypt(item.recipient()));
            mail.setSubject(item.subject());
            mail.setText(protector.decrypt(item.body()));
            try {
                sender.send(mail);
                jdbc.update("DELETE FROM notify.mail_outbox WHERE id=?",item.id());
            } catch (MailException e) {
                jdbc.update("""
                        UPDATE notify.mail_outbox SET attempts=attempts+1,
                        retry_at=now()+CASE WHEN attempts=0 THEN interval '15 seconds' ELSE interval '1 minute' END
                        WHERE id=?
                        """,item.id());
                log.warn("SMTP delivery deferred for item {}", item.id());
            }
        }
    }
}
