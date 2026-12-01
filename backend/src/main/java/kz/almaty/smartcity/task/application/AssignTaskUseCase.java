package kz.almaty.smartcity.task.application;

import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import kz.almaty.smartcity.task.domain.Task;
import kz.almaty.smartcity.task.domain.TaskStatus;
import kz.almaty.smartcity.task.domain.TaskStatusHistoryEntry;
import kz.almaty.smartcity.task.infrastructure.TaskRepository;
import kz.almaty.smartcity.task.infrastructure.TaskStatusHistoryRepository;
import kz.almaty.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AssignTaskUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;
    private final TaskLocker locker;
    private final TaskStatusHistoryRepository historyRepository;
    private final org.springframework.context.ApplicationEventPublisher events;

    public AssignTaskUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository, TaskStatusHistoryRepository historyRepository,
                             org.springframework.context.ApplicationEventPublisher events, TaskLocker locker) {
        this.locker = locker;
        this.events = events;
        this.taskRepository = taskRepository;
        this.access = access;
        this.historyRepository = historyRepository;
    }

    @Transactional
    public void assign(UUID taskId, UUID assigneeId, UUID changedBy) {
        locker.lock(taskId);
        Task task = taskRepository.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        access.requireDepartmentHead(task.getDepartmentId());
        access.requireActiveAssigneeInDepartment(assigneeId, task.getDepartmentId());
        TaskStatus previous = task.getStatus();
        task.assign(assigneeId);
        taskRepository.save(task);
        historyRepository.save(new TaskStatusHistoryEntry(taskId, previous, task.getStatus(), "Assigned.", changedBy));
        events.publishEvent(new TaskStatusChangedEvent(taskId, task.getComplaintId(), task.getStatus(), null, changedBy));
        events.publishEvent(new TaskAssignedEvent(taskId, assigneeId, task.getTitle(), task.getSlaDueAt()));
    }
}
