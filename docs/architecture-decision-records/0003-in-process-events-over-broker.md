# ADR 0003: In-process domain events instead of RabbitMQ

**Status:** Accepted
**Date:** 2026-08-06

## Context
v1 used RabbitMQ so modules (Complaint, Task, Notification, GIS, Audit) could react to
each other's changes without direct coupling. At one deployable, one JVM, one database,
a broker adds an entire extra piece of infrastructure to run and explain for a benefit
(process isolation, independent scaling, cross-restart delivery guarantees) that does
not apply here.

## Decision
Use Spring's `ApplicationEventPublisher` with a documented, non-negotiable convention
(`shared/event/DomainEvent.java`): events are published from inside the same
`@Transactional` boundary that persisted the change, and consumed only via
`@TransactionalEventListener(phase = AFTER_COMMIT)`, never plain `@EventListener`, so a
listener can never react to a change that could still be rolled back.

## Consequences
- Same decoupling pattern as v1 (Complaint doesn't know who listens) survives as a
  legitimate architectural talking point -- "event-driven modules inside a modular
  monolith" -- without operating a broker.
- `shared/event/DomainAuditableEvent.java` lets the future `audit` module subscribe
  once, generically, to every module's significant events, rather than needing
  broker-specific routing/exchange configuration.
- Known, accepted gap vs. a real broker: an event published but not yet processed is
  lost if the process crashes between commit and listener execution (no persistent
  queue). At this deployment scale (single instance, Docker Compose, thesis timeline)
  this is judged an acceptable trade-off; a message broker is the documented upgrade
  path if the project ever needs multi-instance scaling or durable cross-restart
  delivery.
