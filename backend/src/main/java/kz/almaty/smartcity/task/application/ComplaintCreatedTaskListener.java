package kz.almaty.smartcity.task.application;

import kz.almaty.smartcity.complaint.domain.event.ComplaintCreatedEvent;
import kz.almaty.smartcity.task.domain.Task;
import kz.almaty.smartcity.task.infrastructure.TaskRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Create the task in the transaction that saves its complaint. */
@Component
public class ComplaintCreatedTaskListener {


    private final TaskRepository taskRepository;

    public ComplaintCreatedTaskListener(TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onComplaintCreated(ComplaintCreatedEvent event) {
        if (taskRepository.existsByComplaintId(event.complaintId())) {
            return; // idempotency guard for redelivery, backed by the UNIQUE constraint below
        }
        Task task = new Task(event.complaintId(), event.title(), event.description(), event.departmentId());
        task.setSlaDueAt(event.slaDueAt());
        taskRepository.save(task);
    }
}
