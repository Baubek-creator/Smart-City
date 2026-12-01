package kz.shymkent.smartcity.notification.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Component
@ConditionalOnProperty(name="app.notification.email-enabled", havingValue="true")
public class SlaMailDelivery {
    private final JdbcTemplate jdbc;
    private final JavaMailSender sender;
    private final String from;

    public SlaMailDelivery(JdbcTemplate jdbc, JavaMailSender sender, @Value("${app.notification.from}") String from) {
        this.jdbc = jdbc;
        this.sender = sender;
        this.from = from;
    }

    private record Delivery(UUID task, UUID recipient, String email) {}

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void deliverNext() {
        var pending = jdbc.query("""
                SELECT m.task_id,m.user_id,u.email FROM notify.sla_mail m JOIN identity.users u ON u.id=m.user_id
                JOIN task.tasks t ON t.id=m.task_id JOIN identity.staff_profiles p ON p.user_id=u.id
                WHERE m.delivered_at IS NULL AND m.retry_at <= now() AND u.status='ACTIVE'
                  AND u.role='DEPARTMENT_HEAD' AND p.department_id=t.department_id
                ORDER BY m.retry_at LIMIT 1 FOR UPDATE OF m SKIP LOCKED
                """, (rs, i) -> new Delivery(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class), rs.getString(3)));
        for (var item : pending) {
            var message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(item.email());
            message.setSubject("Smart Shymkent — SLA overdue");
            message.setText("Task " + item.task() + " exceeded its SLA.");
            try {
                sender.send(message);
                jdbc.update("UPDATE notify.sla_mail SET delivered_at=now() WHERE task_id=? AND user_id=?", item.task(), item.recipient());
            } catch (MailException ex) {
                jdbc.update("UPDATE notify.sla_mail SET retry_at=now()+interval '1 minute' WHERE task_id=? AND user_id=?", item.task(), item.recipient());
            }
        }
    }
}
