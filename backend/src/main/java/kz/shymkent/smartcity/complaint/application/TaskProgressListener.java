package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import kz.shymkent.smartcity.task.application.TaskStatusChangedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Keeps the complaint in step with its task. Synchronous: both sides commit together or not at all. */
@Component
public class TaskProgressListener {

    private final UpdateComplaintStatusUseCase complaints;

    public TaskProgressListener(UpdateComplaintStatusUseCase complaints) {
        this.complaints = complaints;
    }

    @EventListener
    public void onTaskStatus(TaskStatusChangedEvent event) {
        if (event.complaintId() == null) return;
        ComplaintStatus target = switch (event.status()) {
            case ASSIGNED -> ComplaintStatus.ASSIGNED;
            case IN_PROGRESS -> ComplaintStatus.IN_PROGRESS;
            case RESOLVED -> ComplaintStatus.RESOLVED;
            case CLOSED -> ComplaintStatus.CLOSED;
            case UNASSIGNED, BLOCKED -> null;
        };
        if (target != null) complaints.followTask(event.complaintId(), target, event.reason(), event.changedBy());
    }
}
