package kz.shymkent.smartcity.shared.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Marker for every cross-module domain event published via
 * {@link org.springframework.context.ApplicationEventPublisher}.
 *
 * <p><b>Publishing convention (non-negotiable):</b> events that other modules react to
 * MUST be published from inside the same {@code @Transactional} boundary that persisted
 * the change, and MUST be consumed with
 * {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} — never
 * plain {@code @EventListener} — so a listener never reacts to a change that could still
 * be rolled back. This is the in-process replacement for the "publish only after
 * durable persistence" guarantee v1 got from a message broker (see roadmap Phase 1,
 * item 2).
 */
public interface DomainEvent {
    UUID eventId();
    Instant occurredAt();
}
