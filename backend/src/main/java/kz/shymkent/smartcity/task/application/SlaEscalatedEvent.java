package kz.shymkent.smartcity.task.application;
import java.util.UUID;
/** Dedicated event with no user data or complaint text. */
public record SlaEscalatedEvent(UUID taskId, UUID departmentId) {}
