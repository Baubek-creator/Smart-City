package kz.shymkent.smartcity.task.infrastructure;

import kz.shymkent.smartcity.task.domain.TaskStatusHistoryEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistoryEntry, UUID> {
    List<TaskStatusHistoryEntry> findByTaskIdOrderByChangedAtAsc(UUID taskId);
}
