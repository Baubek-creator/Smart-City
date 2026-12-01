package kz.almaty.smartcity.task.application;

import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import kz.almaty.smartcity.task.domain.TaskComment;
import kz.almaty.smartcity.task.infrastructure.TaskCommentRepository;
import kz.almaty.smartcity.task.infrastructure.TaskRepository;
import kz.almaty.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AddTaskCommentUseCase {

    private final TaskRepository taskRepository;
    private final DepartmentAccessPolicy access;
    private final TaskCommentRepository commentRepository;

    public AddTaskCommentUseCase(DepartmentAccessPolicy access, TaskRepository taskRepository, TaskCommentRepository commentRepository) {
        this.taskRepository = taskRepository;
        this.access = access;
        this.commentRepository = commentRepository;
    }

    @Transactional
    public UUID add(UUID taskId, UUID authorId, String body, boolean internal) {
        var task = taskRepository.findById(taskId).orElseThrow(() -> new ResourceNotFoundException("Task not found."));
        access.requireDepartment(task.getDepartmentId());
        TaskComment comment = new TaskComment(taskId, authorId, body, internal);
        commentRepository.save(comment);
        return comment.getId();
    }
}
