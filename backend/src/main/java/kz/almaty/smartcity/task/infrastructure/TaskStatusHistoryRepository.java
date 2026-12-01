package kz.almaty.smartcity.task.infrastructure;

import kz.almaty.smartcity.task.domain.TaskStatusHistoryEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistoryEntry, UUID> {
    List<TaskStatusHistoryEntry> findByTaskIdOrderByChangedAtAsc(UUID taskId);
}
