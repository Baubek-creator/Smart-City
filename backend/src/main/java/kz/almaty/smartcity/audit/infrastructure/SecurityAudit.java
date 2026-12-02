package kz.almaty.smartcity.audit.infrastructure;

import kz.almaty.smartcity.shared.security.ClientAddress;
import kz.almaty.smartcity.shared.security.CurrentUser;
import kz.almaty.smartcity.shared.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Refusals and administrator actions. Survives a rollback of the refused operation. */
@Component
public class SecurityAudit {

    private static final Logger log = LoggerFactory.getLogger(SecurityAudit.class);
    private final JdbcTemplate jdbc;
    private final ClientAddress address;

    public SecurityAudit(JdbcTemplate jdbc, ClientAddress address) {
        this.jdbc = jdbc;
        this.address = address;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String targetType, UUID target, String details) {
        UUID actor = CurrentUser.get().map(UserPrincipal::getUserId).orElse(null);
        jdbc.update("INSERT INTO audit.audit_log (actor_user_id,action,target_type,target_id,details,ip_address) VALUES (?,?,?,?,?,?)",
                actor, action, targetType, target, details, address.current());
        // A copy for the separate log store (ASVS 16.4.3).
        log.info("AUDIT action={} actor={} target={}:{} details={}", action, actor, targetType, target, details);
    }

    /** Never lets a logging problem change the answer to the client. */
    public void refused(String kind, String method, String path) {
        String where = method + " " + path.replaceAll("[^\\w/.-]", "_");
        try {
            record(kind, "request", null, where.substring(0, Math.min(200, where.length())));
        } catch (RuntimeException e) {
            log.warn("Security event {} at {} could not be stored", kind, where);
        }
    }
}
