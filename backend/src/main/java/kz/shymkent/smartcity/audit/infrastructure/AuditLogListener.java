package kz.shymkent.smartcity.audit.infrastructure;

import kz.shymkent.smartcity.shared.event.DomainAuditableEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Minimal durable audit ingestion, in the originating transaction. */
@Component
public class AuditLogListener {
    private final JdbcTemplate jdbc;
    public AuditLogListener(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    @TransactionalEventListener(phase=TransactionPhase.BEFORE_COMMIT, fallbackExecution=true)
    public void onEvent(DomainAuditableEvent event) {
        jdbc.update("INSERT INTO audit.audit_log (id,actor_user_id,action,target_type,target_id,details,occurred_at) " +
                        "VALUES (?,?,?,?,?,?,?)", event.eventId(),event.actorUserId(),event.action(),
                event.targetType(),event.targetId(),event.details(),java.sql.Timestamp.from(event.occurredAt()));
    }
}
