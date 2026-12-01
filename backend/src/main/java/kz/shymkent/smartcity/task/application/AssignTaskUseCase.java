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
public class AssignTaskUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;
    private final TaskStatusHistoryRepository historyRepository;

    public AssignTaskUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository, TaskStatusHistoryRepository historyRepository) {
        this.taskRepository = taskRepository;
        this.access = access;
        this.historyRepository = historyRepository;
    }

    @Transactional
    public void assign(UUID taskId, UUID assigneeId, UUID changedBy) {
        Task task = taskRepository.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        access.requireDepartmentHead(task.getDepartmentId());
        access.requireActiveAssigneeInDepartment(assigneeId, task.getDepartmentId());
        TaskStatus previous = task.getStatus();
        task.assign(assigneeId);
        taskRepository.save(task);
        historyRepository.save(new TaskStatusHistoryEntry(taskId, previous, task.getStatus(), "Assigned.", changedBy));
    }
}
