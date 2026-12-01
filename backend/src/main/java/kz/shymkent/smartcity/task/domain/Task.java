package kz.shymkent.smartcity.task.domain;

import jakarta.persistence.*;
import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/**
 * Maps to {@code task.tasks} (mini-project #4, "поручения"). {@code complaintId} is
 * nullable and UNIQUE -- most tasks are auto-created one-per-complaint by
 * {@code ComplaintCreatedTaskListener}, but a department head or executive can also
 * create a standalone directive with no complaint behind it (an actual поручение in the
 * traditional sense), which is exactly why the column is nullable rather than required.
 */
@Entity
@Table(name = "tasks", schema = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "complaint_id", unique = true)
    private UUID complaintId;

    @Column(nullable = false)
    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.UNASSIGNED;

    @Column(name = "assignee_id")
    private UUID assigneeId;

    @Column(name = "department_id", nullable = false)
    private UUID departmentId;

    @Column(name = "sla_due_at")
    private Instant slaDueAt;

    @Column(name = "sla_paused", nullable = false)
    private boolean slaPaused = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected Task() {
    }

    public Task(UUID complaintId, String title, String description, UUID departmentId) {
        this.complaintId = complaintId;
        this.title = title;
        this.description = description;
        this.departmentId = departmentId;
    }

    public void assign(UUID assigneeId) {
        if (status.isFinished()) throw new ConflictException("A finished task cannot be assigned.");
        this.assigneeId = assigneeId;
        if (status == TaskStatus.UNASSIGNED) this.status = TaskStatus.ASSIGNED;
    }

    public void changeStatus(TaskStatus target, String reason) {
        if (!status.next().contains(target)) {
            throw new ConflictException("The task cannot move from " + status + " to " + target + ".");
        }
        if ((target == TaskStatus.BLOCKED || (target == TaskStatus.RESOLVED && complaintId != null))
                && (reason == null || reason.isBlank())) {
            throw new ValidationException("A comment is required.");
        }
        this.status = target;
    }

    /** The complaint was handed to another department: the new one assigns its own people. */
    public void moveToDepartment(UUID departmentId) {
        this.departmentId = departmentId;
        this.assigneeId = null;
        this.status = TaskStatus.UNASSIGNED;
    }

    /** Follows the complaint. Returns false when nothing changed. */
    public boolean follow(TaskStatus target) {
        if (status == target || status == TaskStatus.CLOSED) return false;
        if (target == TaskStatus.RESOLVED && assigneeId == null) target = TaskStatus.CLOSED;
        if (target == TaskStatus.IN_PROGRESS && (assigneeId == null || status.isFinished())) return false;
        this.status = target;
        return true;
    }

    public UUID getId() { return id; }
    public UUID getComplaintId() { return complaintId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public TaskStatus getStatus() { return status; }
    public UUID getAssigneeId() { return assigneeId; }
    public UUID getDepartmentId() { return departmentId; }
    public Instant getSlaDueAt() { return slaDueAt; }
    public void setSlaDueAt(Instant slaDueAt) { this.slaDueAt = slaDueAt; }
    public boolean isSlaPaused() { return slaPaused; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
