package kz.shymkent.smartcity.task.application;

import java.time.Instant;
import java.util.UUID;

public record TaskAssignedEvent(UUID taskId, UUID assigneeId, String title, Instant dueAt) {
}
