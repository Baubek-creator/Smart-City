package kz.shymkent.smartcity.ai.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code ai.conversation_sessions}. {@code pseudonym} is a display handle, not
 *  identifying data (BR-AI-04) -- see {@code AskAssistantUseCase} for how it's derived. */
@Entity
@Table(name = "conversation_sessions", schema = "ai")
public class ConversationSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "access_token_hash", length = 64)
    private String accessTokenHash;

    @Column(name = "citizen_id")
    private UUID citizenId;

    @Column(nullable = false)
    private String pseudonym;

    @Column(nullable = false)
    private String language = "kk";

    @Column(nullable = false)
    private boolean escalated = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ConversationSession() {
    }

    public ConversationSession(UUID citizenId, String pseudonym, String language) {
        this.citizenId = citizenId;
        this.pseudonym = pseudonym;
        this.language = language;
    }

    public String getAccessTokenHash() { return accessTokenHash; }
    public void setAccessTokenHash(String hash) { this.accessTokenHash = hash; }

    public void escalate() {
        this.escalated = true;
    }

    public UUID getId() { return id; }
    public UUID getCitizenId() { return citizenId; }
    public String getPseudonym() { return pseudonym; }
    public String getLanguage() { return language; }
    public boolean isEscalated() { return escalated; }
    public Instant getCreatedAt() { return createdAt; }
}
