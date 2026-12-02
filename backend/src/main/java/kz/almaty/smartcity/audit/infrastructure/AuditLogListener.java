package kz.almaty.smartcity.audit.infrastructure;

import kz.almaty.smartcity.shared.event.DomainAuditableEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Minimal durable audit ingestion, in the originating transaction. */
@Component
public class AuditLogListener {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AuditLogListener.class);
    private final JdbcTemplate jdbc;
    private final kz.almaty.smartcity.shared.security.ClientAddress address;
    public AuditLogListener(JdbcTemplate jdbc, kz.almaty.smartcity.shared.security.ClientAddress address) {this.jdbc=jdbc;this.address=address;}
    @TransactionalEventListener(phase=TransactionPhase.BEFORE_COMMIT, fallbackExecution=true)
    public void onEvent(DomainAuditableEvent event) {
        jdbc.update("INSERT INTO audit.audit_log (id,actor_user_id,action,target_type,target_id,details,occurred_at,ip_address) " +
                        "VALUES (?,?,?,?,?,?,?,?)", event.eventId(),event.actorUserId(),event.action(),
                event.targetType(),event.targetId(),event.details(),java.sql.Timestamp.from(event.occurredAt()), address.current());
        LOG.info("AUDIT action={} actor={} target={}:{} details={}", event.action(), event.actorUserId(), event.targetType(), event.targetId(), event.details());
    }
}
