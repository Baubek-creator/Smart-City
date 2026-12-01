package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.complaint.domain.event.ComplaintCreatedEvent;
import kz.shymkent.smartcity.task.domain.Task;
import kz.shymkent.smartcity.task.infrastructure.TaskRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Create the task in the transaction that saves its complaint. */
@Component
public class ComplaintCreatedTaskListener {


    private final TaskRepository taskRepository;
    private final long slaHours;

    public ComplaintCreatedTaskListener(TaskRepository taskRepository,
            @org.springframework.beans.factory.annotation.Value("${app.sla.default-hours:72}") long slaHours) {
        this.taskRepository = taskRepository;
        this.slaHours = slaHours;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onComplaintCreated(ComplaintCreatedEvent event) {
        if (taskRepository.existsByComplaintId(event.complaintId())) {
            return; // idempotency guard for redelivery, backed by the UNIQUE constraint below
        }
        Task task = new Task(event.complaintId(), event.title(), event.description(), event.departmentId());
        task.setSlaDueAt(java.time.Instant.now().plus(slaHours, java.time.temporal.ChronoUnit.HOURS));
        taskRepository.save(task);
    }
}
