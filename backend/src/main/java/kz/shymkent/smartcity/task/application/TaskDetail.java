package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.task.domain.TaskStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TaskDetail(UUID id, UUID complaintId, String title, String description, TaskStatus status,
                          UUID assigneeId, UUID departmentId, Instant slaDueAt, boolean slaPaused,
                          Instant createdAt, Instant updatedAt, List<HistoryItem> history, List<CommentItem> comments,
                          List<TaskStatus> allowedStatuses) {

    public record HistoryItem(TaskStatus fromStatus, TaskStatus toStatus, String reason, Instant changedAt) {
    }

    public record CommentItem(UUID id, UUID authorId, String body, boolean internal, Instant createdAt) {
    }
}
