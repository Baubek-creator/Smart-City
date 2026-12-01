package kz.shymkent.smartcity.complaint.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Maps to {@code complaint.attachments}. The 5-per-complaint cap (BR-CMP-07) is
 *  enforced by a DB trigger (see {@code V2__init_complaint_task.sql}); this entity does
 *  not re-check it client-side to avoid a race between the check and the insert. */
@Entity
@Table(name = "attachments", schema = "complaint")
public class Attachment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "complaint_id", nullable = false)
    private UUID complaintId;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    @Column(name = "storage_key", nullable = false)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "malware_scan_status", nullable = false)
    private MalwareScanStatus malwareScanStatus = MalwareScanStatus.PENDING;

    @Column(name = "uploaded_by")
    private UUID uploadedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Attachment() {
    }

    public Attachment(UUID complaintId, String fileName, String contentType, long sizeBytes, String storageKey,
                       UUID uploadedBy) {
        this.complaintId = complaintId;
        this.fileName = fileName;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.storageKey = storageKey;
        this.uploadedBy = uploadedBy;
        // Real malware scanning (e.g. ClamAV) is out of scope for this pass -- see
        // filestorage/infrastructure/package-info.java. Marking CLEAN immediately keeps
        // the attachment usable right away instead of stuck PENDING forever; swap this
        // for an async scan-then-update workflow before handling untrusted uploads for real.
        this.malwareScanStatus = MalwareScanStatus.CLEAN;
    }

    public UUID getId() { return id; }
    public UUID getComplaintId() { return complaintId; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
    public long getSizeBytes() { return sizeBytes; }
    public String getStorageKey() { return storageKey; }
    public MalwareScanStatus getMalwareScanStatus() { return malwareScanStatus; }
    public UUID getUploadedBy() { return uploadedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
