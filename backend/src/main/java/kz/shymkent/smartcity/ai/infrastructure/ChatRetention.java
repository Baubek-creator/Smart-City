package kz.shymkent.smartcity.ai.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Removes conversations nobody continued for the agreed time. Off unless CHAT_RETENTION_DAYS is set. */
@Component
@ConditionalOnExpression("${app.chat.retention-days:0} > 0")
public class ChatRetention {

    private final JdbcTemplate jdbc;
    private final int days;

    public ChatRetention(JdbcTemplate jdbc, @Value("${app.chat.retention-days}") int days) {
        this.jdbc = jdbc;
        this.days = days;
    }

    @Scheduled(cron = "0 45 3 * * *")
    public void purge() {
        jdbc.update("""
                DELETE FROM ai.conversation_sessions s WHERE s.created_at < now() - ? * interval '1 day'
                AND NOT EXISTS (SELECT 1 FROM ai.conversation_messages m
                    WHERE m.session_id = s.id AND m.created_at >= now() - ? * interval '1 day')
                """, days, days);
    }
}
