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
    private final TaskStatusHistoryRepository historyRepository;

    public UpdateTaskStatusUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository, TaskStatusHistoryRepository historyRepository) {
        this.taskRepository = taskRepository;
        this.access = access;
        this.historyRepository = historyRepository;
    }

    @Transactional
    public void updateStatus(UUID taskId, TaskStatus newStatus, String reason, UUID changedBy) {
        Task task = taskRepository.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        access.requireDepartment(task.getDepartmentId());
        TaskStatus previous = task.getStatus();
        task.changeStatus(newStatus);
        taskRepository.save(task);
        if (previous != newStatus) {
            historyRepository.save(new TaskStatusHistoryEntry(taskId, previous, newStatus, reason, changedBy));
        }
    }
}
