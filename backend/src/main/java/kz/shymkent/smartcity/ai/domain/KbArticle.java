package kz.shymkent.smartcity.ai.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code ai.kb_articles} -- the FAQ/knowledge-base backing the AI Assistant
 *  (mini-project #2). Embeddings ({@code ai.kb_article_embeddings}, pgvector) are not
 *  mapped/used in this pass -- the assistant ranks articles by keyword overlap instead
 *  (see {@code AskAssistantUseCase}), which needs no embedding model or extra
 *  infrastructure and is fully explainable; swapping in real vector search later only
 *  touches that one class. */
@Entity
@Table(name = "kb_articles", schema = "ai")
public class KbArticle {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KbArticleStatus status = KbArticleStatus.DRAFT;

    @Column(nullable = false)
    private boolean sensitive = false;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected KbArticle() {
    }

    public UUID getId() { return id; }
    public String getSlug() { return slug; }
    public KbArticleStatus getStatus() { return status; }
    public boolean isSensitive() { return sensitive; }
    public UUID getCreatedBy() { return createdBy; }
    public UUID getReviewedBy() { return reviewedBy; }
    public Instant getPublishedAt() { return publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
