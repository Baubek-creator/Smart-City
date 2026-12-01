package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.shared.exception.ValidationException;
import kz.shymkent.smartcity.task.domain.Task;
import kz.shymkent.smartcity.task.infrastructure.TaskRepository;
import kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** A standalone поручение -- a directive with no citizen complaint behind it, created
 *  directly by a department head or executive. */
@Service
public class CreateManualTaskUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;
    private final long slaHours;

    public CreateManualTaskUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository,
            @org.springframework.beans.factory.annotation.Value("${app.sla.default-hours:72}") long slaHours) {
        this.taskRepository = taskRepository;
        this.access = access;
        this.slaHours = slaHours;
    }

    @Transactional
    public UUID create(String title, String description, UUID departmentId) {
        if (title == null || title.isBlank()) {
            throw new ValidationException("Title is required.");
        }
        if (departmentId == null) {
            throw new ValidationException("A department must be selected.");
        }
        access.requireDepartmentHead(departmentId);
        Task task = new Task(null, title.trim(), description, departmentId);
        task.setSlaDueAt(java.time.Instant.now().plus(slaHours, java.time.temporal.ChronoUnit.HOURS));
        taskRepository.save(task);
        return task.getId();
    }
}
