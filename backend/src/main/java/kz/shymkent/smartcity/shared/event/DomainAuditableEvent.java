package kz.shymkent.smartcity.shared.event;

import java.util.UUID;

/**
 * Implemented by any domain event that must produce an {@code audit.audit_log} entry.
 * The {@code audit} module (Phase 13) subscribes once, generically, to this marker
 * interface via {@code @EventListener(DomainAuditableEvent.class)} — every module gets
 * audit coverage automatically just by having its events implement this, instead of the
 * audit module needing to know about each module's concrete event types individually.
 */
public interface DomainAuditableEvent extends DomainEvent {

    /** Nullable: system-initiated events (e.g. scheduled SLA breach scan) have no actor. */
    UUID actorUserId();

    /** Short, stable action code, e.g. {@code "COMPLAINT_STATUS_CHANGED"}. */
    String action();

    /** The module-level aggregate type this event concerns, e.g. {@code "complaint"}. */
    String targetType();

    UUID targetId();

    /** Human-readable, non-sensitive summary suitable for the audit log viewer. */
    String details();
}
