package kz.shymkent.smartcity.shared.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Convenience base class for domain events — generates the id/timestamp so each
 * concrete event only has to declare its own payload fields.
 */
public abstract class AbstractDomainEvent implements DomainEvent {

    private final UUID eventId = UUID.randomUUID();
    private final Instant occurredAt = Instant.now();

    @Override
    public UUID eventId() {
        return eventId;
    }

    @Override
    public Instant occurredAt() {
        return occurredAt;
    }
}
