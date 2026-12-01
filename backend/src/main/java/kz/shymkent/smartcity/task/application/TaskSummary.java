package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.task.domain.Task;
import kz.shymkent.smartcity.task.domain.TaskStatus;

import java.time.Instant;
import java.util.UUID;

public record TaskSummary(UUID id, UUID complaintId, String title, TaskStatus status, UUID assigneeId,
                           UUID departmentId, Instant slaDueAt, Instant createdAt, Instant updatedAt) {
    public static TaskSummary from(Task t) {
        return new TaskSummary(t.getId(), t.getComplaintId(), t.getTitle(), t.getStatus(), t.getAssigneeId(),
                t.getDepartmentId(), t.getSlaDueAt(), t.getCreatedAt(), t.getUpdatedAt());
    }
}
