package kz.shymkent.smartcity.complaint.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code complaint.status_history} -- append-only audit trail of every status
 *  transition, shown to the citizen on the tracking page and to staff on the detail view. */
@Entity
@Table(name = "status_history", schema = "complaint")
public class StatusHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "complaint_id", nullable = false)
    private UUID complaintId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private ComplaintStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false)
    private ComplaintStatus toStatus;

    private String note;

    @Column(name = "changed_by")
    private UUID changedBy;

    @CreationTimestamp
    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected StatusHistoryEntry() {
    }

    public StatusHistoryEntry(UUID complaintId, ComplaintStatus fromStatus, ComplaintStatus toStatus, String note,
                               UUID changedBy) {
        this.complaintId = complaintId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.note = note;
        this.changedBy = changedBy;
    }

    public UUID getId() { return id; }
    public UUID getComplaintId() { return complaintId; }
    public ComplaintStatus getFromStatus() { return fromStatus; }
    public ComplaintStatus getToStatus() { return toStatus; }
    public String getNote() { return note; }
    public UUID getChangedBy() { return changedBy; }
    public Instant getChangedAt() { return changedAt; }
}
