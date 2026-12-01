package kz.shymkent.smartcity.task.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "comments", schema = "task")
public class TaskComment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "author_id")
    private UUID authorId;

    @Column(nullable = false)
    private String body;

    @Column(name = "is_internal", nullable = false)
    private boolean internal = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TaskComment() {
    }

    public TaskComment(UUID taskId, UUID authorId, String body, boolean internal) {
        this.taskId = taskId;
        this.authorId = authorId;
        this.body = body;
        this.internal = internal;
    }

    public UUID getId() { return id; }
    public UUID getTaskId() { return taskId; }
    public UUID getAuthorId() { return authorId; }
    public String getBody() { return body; }
    public boolean isInternal() { return internal; }
    public Instant getCreatedAt() { return createdAt; }
}
