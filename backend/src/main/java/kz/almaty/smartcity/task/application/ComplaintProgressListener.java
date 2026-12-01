package kz.almaty.smartcity.task.application;

import kz.almaty.smartcity.complaint.domain.event.ComplaintReassignedEvent;
import kz.almaty.smartcity.complaint.domain.event.ComplaintStatusChangedEvent;
import kz.almaty.smartcity.shared.security.CurrentUser;
import kz.almaty.smartcity.shared.security.UserPrincipal;
import kz.almaty.smartcity.task.domain.Task;
import kz.almaty.smartcity.task.domain.TaskStatus;
import kz.almaty.smartcity.task.domain.TaskStatusHistoryEntry;
import kz.almaty.smartcity.task.infrastructure.TaskRepository;
import kz.almaty.smartcity.task.infrastructure.TaskStatusHistoryRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Keeps the task in step with its complaint, inside the transaction that changed the complaint. */
@Component
public class ComplaintProgressListener {

    private final TaskRepository tasks;
    private final TaskStatusHistoryRepository history;

    public ComplaintProgressListener(TaskRepository tasks, TaskStatusHistoryRepository history) {
        this.tasks = tasks;
        this.history = history;
    }

    @EventListener
    public void onComplaintStatus(ComplaintStatusChangedEvent event) {
        TaskStatus target = switch (event.toStatus()) {
            case IN_PROGRESS -> TaskStatus.IN_PROGRESS;
            case RESOLVED -> TaskStatus.RESOLVED;
            case REJECTED, CLOSED -> TaskStatus.CLOSED;
            case SUBMITTED, UNDER_REVIEW, ASSIGNED -> null;
        };
        if (target == null) return;
        UUID actor = CurrentUser.get().map(UserPrincipal::getUserId).orElse(null);
        tasks.findByComplaintId(event.complaintId()).ifPresent(task -> {
            TaskStatus previous = task.getStatus();
            if (target == TaskStatus.IN_PROGRESS && task.getAssigneeId() == null) {
                var user = CurrentUser.get().orElse(null);
                // An employee who starts the work becomes its assignee. A manager has to choose one.
                if (user == null || user.getRole() != kz.almaty.smartcity.shared.security.Role.DEPARTMENT_STAFF) {
                    throw new kz.almaty.smartcity.shared.exception.ConflictException("Assign the task to an employee first.");
                }
                task.assign(user.getUserId());
            }
            if (task.follow(target)) record(task, previous, "Complaint " + event.toStatus(), actor);
        });
    }

    @EventListener
    public void onReassigned(ComplaintReassignedEvent event) {
        tasks.findByComplaintId(event.complaintId()).ifPresent(task -> {
            TaskStatus previous = task.getStatus();
            task.moveToDepartment(event.departmentId());
            record(task, previous, "Moved to another department.", event.changedBy());
        });
    }

    private void record(Task task, TaskStatus previous, String reason, UUID actor) {
        tasks.save(task);
        history.save(new TaskStatusHistoryEntry(task.getId(), previous, task.getStatus(), reason, actor));
    }
}
