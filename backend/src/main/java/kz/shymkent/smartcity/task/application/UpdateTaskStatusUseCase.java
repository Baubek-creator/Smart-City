package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.task.domain.Task;
import kz.shymkent.smartcity.task.domain.TaskStatus;
import kz.shymkent.smartcity.task.domain.TaskStatusHistoryEntry;
import kz.shymkent.smartcity.task.infrastructure.TaskRepository;
import kz.shymkent.smartcity.task.infrastructure.TaskStatusHistoryRepository;
import kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UpdateTaskStatusUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;
    private final TaskLocker locker;
    private final TaskStatusHistoryRepository historyRepository;
    private final org.springframework.context.ApplicationEventPublisher events;

    public UpdateTaskStatusUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository, TaskStatusHistoryRepository historyRepository,
                                   org.springframework.context.ApplicationEventPublisher events, TaskLocker locker) {
        this.locker = locker;
        this.events = events;
        this.taskRepository = taskRepository;
        this.access = access;
        this.historyRepository = historyRepository;
    }

    @Transactional
    public void updateStatus(UUID taskId, TaskStatus newStatus, String reason, UUID changedBy) {
        locker.lock(taskId);
        Task task = taskRepository.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        access.requireDepartment(task.getDepartmentId());
        var actor = kz.shymkent.smartcity.shared.security.CurrentUser.require();
        if (actor.getRole() == kz.shymkent.smartcity.shared.security.Role.DEPARTMENT_STAFF
                && !changedBy.equals(task.getAssigneeId())) {
            throw new kz.shymkent.smartcity.shared.exception.ForbiddenException("Only the assignee or the head can update this task.");
        }
        TaskStatus previous = task.getStatus();
        task.changeStatus(newStatus, reason);
        taskRepository.save(task);
        historyRepository.save(new TaskStatusHistoryEntry(taskId, previous, newStatus, reason, changedBy));
        events.publishEvent(new TaskStatusChangedEvent(taskId, task.getComplaintId(), newStatus, reason, changedBy));
    }
}
