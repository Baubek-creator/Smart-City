package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.task.domain.TaskStatus;

import java.util.UUID;

public record TaskStatusChangedEvent(UUID taskId, UUID complaintId, TaskStatus status, String reason, UUID changedBy) {
}
