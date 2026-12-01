package kz.almaty.smartcity.task.application;

import kz.almaty.smartcity.shared.dto.PageResponse;
import kz.almaty.smartcity.task.domain.TaskStatus;
import kz.almaty.smartcity.task.infrastructure.TaskRepository;
import org.springframework.data.domain.Pageable;
import kz.almaty.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ListTasksUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;

    public ListTasksUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository) {
        this.taskRepository = taskRepository;
        this.access = access;
    }

    public PageResponse<TaskSummary> mine(UUID assigneeId, TaskStatus status, Pageable pageable) {
        if (!kz.almaty.smartcity.shared.security.CurrentUser.requireUserId().equals(assigneeId)) {
            throw new kz.almaty.smartcity.shared.exception.ForbiddenException("Cannot list another user's tasks.");
        }
        return status == null
                ? PageResponse.of(taskRepository.findByAssigneeIdOrderByCreatedAtDesc(assigneeId, pageable), TaskSummary::from)
                : PageResponse.of(taskRepository.findByAssigneeIdAndStatusOrderByCreatedAtDesc(assigneeId, status, pageable), TaskSummary::from);
    }

    public PageResponse<TaskSummary> queue(UUID departmentId, TaskStatus status, Pageable pageable) {
        if (departmentId == null) {
            var principal = kz.almaty.smartcity.shared.security.CurrentUser.require();
            if (principal.getRole() != kz.almaty.smartcity.shared.security.Role.CITY_EXECUTIVE &&
                    principal.getRole() != kz.almaty.smartcity.shared.security.Role.SYSTEM_ADMINISTRATOR) {
                departmentId = principal.getDepartmentId();
            }
        }
        if (departmentId != null) access.requireDepartment(departmentId);
        if (departmentId == null) access.requireDepartment(null);
        if (departmentId != null && status != null) {
            return PageResponse.of(taskRepository.findByDepartmentIdAndStatusOrderByCreatedAtDesc(departmentId, status, pageable), TaskSummary::from);
        }
        if (departmentId != null) {
            return PageResponse.of(taskRepository.findByDepartmentIdOrderByCreatedAtDesc(departmentId, pageable), TaskSummary::from);
        }
        if (status != null) {
            return PageResponse.of(taskRepository.findByStatusOrderByCreatedAtDesc(status, pageable), TaskSummary::from);
        }
        return PageResponse.of(taskRepository.findAllByOrderByCreatedAtDesc(pageable), TaskSummary::from);
    }
}
