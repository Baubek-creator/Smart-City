package kz.shymkent.smartcity.task.application;

import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.task.domain.Task;
import kz.shymkent.smartcity.task.infrastructure.TaskCommentRepository;
import kz.shymkent.smartcity.task.infrastructure.TaskRepository;
import kz.shymkent.smartcity.task.infrastructure.TaskStatusHistoryRepository;
import kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GetTaskDetailUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;
    private final TaskStatusHistoryRepository historyRepository;
    private final TaskCommentRepository commentRepository;

    public GetTaskDetailUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository, TaskStatusHistoryRepository historyRepository,
                                 TaskCommentRepository commentRepository) {
        this.taskRepository = taskRepository;
        this.access = access;
        this.historyRepository = historyRepository;
        this.commentRepository = commentRepository;
    }

    public TaskDetail byId(UUID id) {
        Task t = taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        access.requireDepartment(t.getDepartmentId());
        var history = historyRepository.findByTaskIdOrderByChangedAtAsc(id).stream()
                .map(h -> new TaskDetail.HistoryItem(h.getFromStatus(), h.getToStatus(), h.getReason(), h.getChangedAt()))
                .toList();
        var comments = commentRepository.findByTaskIdOrderByCreatedAtAsc(id).stream()
                .map(c -> new TaskDetail.CommentItem(c.getId(), c.getAuthorId(), c.getBody(), c.isInternal(), c.getCreatedAt()))
                .toList();
        return new TaskDetail(t.getId(), t.getComplaintId(), t.getTitle(), t.getDescription(), t.getStatus(),
                t.getAssigneeId(), t.getDepartmentId(), t.getSlaDueAt(), t.isSlaPaused(), t.getCreatedAt(),
                t.getUpdatedAt(), history, comments,
                t.getStatus().next().stream().sorted().toList());
    }
}
