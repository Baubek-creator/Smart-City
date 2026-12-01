package kz.almaty.smartcity.task.application;

import kz.almaty.smartcity.task.domain.TaskStatus;

import java.util.UUID;

public record TaskStatusChangedEvent(UUID taskId, UUID complaintId, TaskStatus status, String reason, UUID changedBy) {
}
