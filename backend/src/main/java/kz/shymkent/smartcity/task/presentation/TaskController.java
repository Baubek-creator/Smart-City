package kz.shymkent.smartcity.task.presentation;

import jakarta.validation.Valid;
import kz.shymkent.smartcity.shared.dto.PageResponse;
import kz.shymkent.smartcity.shared.security.CurrentUser;
import kz.shymkent.smartcity.shared.security.Role;
import kz.shymkent.smartcity.shared.security.UserPrincipal;
import kz.shymkent.smartcity.task.application.*;
import kz.shymkent.smartcity.task.domain.TaskStatus;
import kz.shymkent.smartcity.task.presentation.dto.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/** Mini-project #4 ("поручения" -- internal task/directive control). Every endpoint is
 *  staff-only; citizens never see this module directly. */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final CreateManualTaskUseCase createManualTaskUseCase;
    private final ListTasksUseCase listTasksUseCase;
    private final GetTaskDetailUseCase getTaskDetailUseCase;
    private final AssignTaskUseCase assignTaskUseCase;
    private final UpdateTaskStatusUseCase updateTaskStatusUseCase;
    private final AddTaskCommentUseCase addTaskCommentUseCase;

    public TaskController(CreateManualTaskUseCase createManualTaskUseCase, ListTasksUseCase listTasksUseCase,
                           GetTaskDetailUseCase getTaskDetailUseCase, AssignTaskUseCase assignTaskUseCase,
                           UpdateTaskStatusUseCase updateTaskStatusUseCase, AddTaskCommentUseCase addTaskCommentUseCase) {
        this.createManualTaskUseCase = createManualTaskUseCase;
        this.listTasksUseCase = listTasksUseCase;
        this.getTaskDetailUseCase = getTaskDetailUseCase;
        this.assignTaskUseCase = assignTaskUseCase;
        this.updateTaskStatusUseCase = updateTaskStatusUseCase;
        this.addTaskCommentUseCase = addTaskCommentUseCase;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Map<String, UUID>> create(@Valid @RequestBody CreateTaskRequest request) {
        UUID id = createManualTaskUseCase.create(request.title(), request.description(), request.departmentId());
        return ResponseEntity.status(201).body(Map.of("taskId", id));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')")
    public PageResponse<TaskSummary> mine(@RequestParam(required = false) String status,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return listTasksUseCase.mine(CurrentUser.requireUserId(), parseStatus(status), pageable(page, size));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public PageResponse<TaskSummary> queue(@RequestParam(required = false) String status,
                                            @RequestParam(required = false) UUID departmentId,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        UserPrincipal principal = CurrentUser.require();
        UUID scope = (principal.getRole() == Role.CITY_EXECUTIVE || principal.getRole() == Role.SYSTEM_ADMINISTRATOR)
                ? departmentId
                : principal.requireDepartmentId();
        return listTasksUseCase.queue(scope, parseStatus(status), pageable(page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public TaskDetail get(@PathVariable UUID id) {
        return getTaskDetailUseCase.byId(id);
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Void> assign(@PathVariable UUID id, @Valid @RequestBody AssignTaskRequest request) {
        assignTaskUseCase.assign(id, request.assigneeId(), CurrentUser.requireUserId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD')")
    public ResponseEntity<Void> updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateTaskStatusRequest request) {
        updateTaskStatusUseCase.updateStatus(id, request.status(), request.reason(), CurrentUser.requireUserId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/comments")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Void> addComment(@PathVariable UUID id, @Valid @RequestBody AddCommentRequest request) {
        addTaskCommentUseCase.add(id, CurrentUser.requireUserId(), request.body(), request.internal());
        return ResponseEntity.status(201).build();
    }

    private TaskStatus parseStatus(String status) {
        return status == null || status.isBlank() ? null : TaskStatus.valueOf(status.toUpperCase());
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
    }
}
