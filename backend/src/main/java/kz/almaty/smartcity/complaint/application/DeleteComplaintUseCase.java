package kz.almaty.smartcity.complaint.application;

import kz.almaty.smartcity.audit.infrastructure.SecurityAudit;
import kz.almaty.smartcity.complaint.domain.ComplaintRetention;
import kz.almaty.smartcity.complaint.domain.ComplaintStatus;
import kz.almaty.smartcity.filestorage.application.FileStorageService;
import kz.almaty.smartcity.shared.exception.ConflictException;
import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Deletes an old finished complaint with everything that belongs to it: its task (with the
 * task's history, comments and reminders), status history and attached files. Active and
 * recently finished complaints are refused with 409 ({@link ComplaintRetention}). The audit
 * log keeps the reference number, so the deletion itself stays traceable.
 */
@Service
public class DeleteComplaintUseCase {

    private static final Logger log = LoggerFactory.getLogger(DeleteComplaintUseCase.class);
    private final JdbcTemplate jdbc;
    private final FileStorageService files;
    private final SecurityAudit audit;

    public DeleteComplaintUseCase(JdbcTemplate jdbc, FileStorageService files, SecurityAudit audit) {
        this.jdbc = jdbc;
        this.files = files;
        this.audit = audit;
    }

    @Transactional
    public void delete(UUID id) {
        var rows = jdbc.query("""
                SELECT reference_number, status,
                       COALESCE((SELECT max(changed_at) FROM complaint.status_history h WHERE h.complaint_id = c.id), updated_at)
                FROM complaint.complaints c WHERE id = ? FOR UPDATE
                """,
                (rs, n) -> new Row(rs.getString(1), ComplaintStatus.valueOf(rs.getString(2)), rs.getTimestamp(3).toInstant()), id);
        if (rows.isEmpty()) throw new ResourceNotFoundException("Complaint not found.");
        Row row = rows.getFirst();
        if (!ComplaintRetention.deletable(row.status(), row.statusChangedAt(), Instant.now())) {
            Instant from = ComplaintRetention.deletableAfter(row.status(), row.statusChangedAt());
            throw new ConflictException(from == null
                    ? "Only closed or rejected complaints can be deleted."
                    : "This complaint can be deleted from " + DateTimeFormatter.ISO_LOCAL_DATE.format(from.atZone(ZoneOffset.UTC)) + ".");
        }
        List<String> storageKeys = jdbc.queryForList("SELECT storage_key FROM complaint.attachments WHERE complaint_id = ?", String.class, id);
        jdbc.update("UPDATE complaint.complaints SET duplicate_of_id = NULL WHERE duplicate_of_id = ?", id);
        jdbc.update("DELETE FROM task.tasks WHERE complaint_id = ?", id); // history, comments and reminders cascade
        jdbc.update("DELETE FROM complaint.complaints WHERE id = ?", id);  // attachments and status history cascade
        audit.record("COMPLAINT_DELETED", "complaint", id, "Deleted " + row.referenceNumber() + " (" + row.status() + ").");
        // Files go only once the rows are really gone.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String key : storageKeys) {
                    try {
                        files.delete(key);
                    } catch (RuntimeException e) {
                        log.warn("Attachment file of a deleted complaint could not be removed: {}", e.getClass().getSimpleName());
                    }
                }
            }
        });
    }

    private record Row(String referenceNumber, ComplaintStatus status, Instant statusChangedAt) {}
}
