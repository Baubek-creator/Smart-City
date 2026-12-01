package kz.shymkent.smartcity.shared.event;

/**
 * Thin, mockable seam around {@link org.springframework.context.ApplicationEventPublisher}
 * so application-layer use cases don't take a direct Spring framework dependency.
 */
public interface DomainEventPublisher {
    void publish(DomainEvent event);
}
