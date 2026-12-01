package kz.shymkent.smartcity.task.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.util.UUID;

/** Hourly monitor, DB-unique deduplication, append-only audit trail. */
@Component
public class SlaEscalationJob {
    private static final Logger log=LoggerFactory.getLogger(SlaEscalationJob.class);
    private final JdbcTemplate jdbc;
    public SlaEscalationJob(JdbcTemplate jdbc) {
        this.jdbc=jdbc;
    }
    @org.springframework.transaction.annotation.Transactional
    @Scheduled(cron="${app.sla.cron:0 0 * * * *}")
    public void checkOverdue() {
        var overdue=jdbc.query("""
                SELECT t.id, t.department_id FROM task.tasks t
                 LEFT JOIN task.sla_escalations e ON e.task_id=t.id
                 WHERE e.task_id IS NULL AND t.sla_due_at < now() AND t.sla_paused=false
                   AND t.status NOT IN ('RESOLVED','CLOSED')
                 ORDER BY t.sla_due_at LIMIT 100
                """,(rs,i)->new SlaEscalatedEvent((UUID)rs.getObject(1),(UUID)rs.getObject(2)));
        for(var item:overdue) {
            int count=jdbc.update("INSERT INTO task.sla_escalations(task_id) VALUES (?) ON CONFLICT DO NOTHING",item.taskId());
            if(count!=1) continue;
            jdbc.update("INSERT INTO audit.audit_log (action,target_type,target_id,details) VALUES (?,?,?,?)",
                    "SLA_ESCALATED","TASK",item.taskId(),"Task overdue; department alert queued");
            jdbc.update("""
                    INSERT INTO notify.sla_mail(task_id, user_id)
                    SELECT ?, u.id FROM identity.staff_profiles p JOIN identity.users u ON u.id=p.user_id
                    WHERE p.department_id=? AND u.role='DEPARTMENT_HEAD' AND u.status='ACTIVE'
                    ON CONFLICT DO NOTHING
                    """, item.taskId(), item.departmentId());
            log.warn("Task {} SLA exceeded; department alert raised.",item.taskId());
        }
    }
}
