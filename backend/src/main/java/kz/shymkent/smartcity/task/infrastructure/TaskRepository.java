package kz.shymkent.smartcity.task.infrastructure;

import kz.shymkent.smartcity.task.domain.Task;
import kz.shymkent.smartcity.task.domain.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    boolean existsByComplaintId(UUID complaintId);
    Optional<Task> findByComplaintId(UUID complaintId);

    Page<Task> findAllByOrderByCreatedAtDesc(Pageable pageable);
    Page<Task> findByStatusOrderByCreatedAtDesc(TaskStatus status, Pageable pageable);
    Page<Task> findByDepartmentIdOrderByCreatedAtDesc(UUID departmentId, Pageable pageable);
    Page<Task> findByDepartmentIdAndStatusOrderByCreatedAtDesc(UUID departmentId, TaskStatus status, Pageable pageable);
    Page<Task> findByAssigneeIdOrderByCreatedAtDesc(UUID assigneeId, Pageable pageable);
    Page<Task> findByAssigneeIdAndStatusOrderByCreatedAtDesc(UUID assigneeId, TaskStatus status, Pageable pageable);

    long countByStatus(TaskStatus status);
    long countByDepartmentId(UUID departmentId);
    long countByDepartmentIdAndStatus(UUID departmentId, TaskStatus status);
}
