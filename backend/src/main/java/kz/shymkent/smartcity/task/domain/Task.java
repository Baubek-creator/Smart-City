package kz.shymkent.smartcity.task.domain;

import jakarta.persistence.*;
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

    protected Task() {
    }

    public Task(UUID complaintId, String title, String description, UUID departmentId) {
        this.complaintId = complaintId;
        this.title = title;
        this.description = description;
        this.departmentId = departmentId;
    }

    public void assign(UUID assigneeId) {
        this.assigneeId = assigneeId;
        this.status = TaskStatus.ASSIGNED;
    }

    /** Mirrors the DB CHECK {@code status = 'UNASSIGNED' OR assignee_id IS NOT NULL}
     *  client-side, so a bad request fails fast with a clear message instead of a raw
     *  constraint-violation 500. */
    public void changeStatus(TaskStatus newStatus) {
        if (newStatus != TaskStatus.UNASSIGNED && assigneeId == null) {
            throw new ValidationException("This task must be assigned to someone before it can move to " + newStatus + ".");
        }
        this.status = newStatus;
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
