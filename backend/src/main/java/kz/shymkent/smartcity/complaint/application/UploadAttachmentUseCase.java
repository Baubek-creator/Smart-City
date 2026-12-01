package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.Attachment;
import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.infrastructure.AttachmentRepository;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.filestorage.application.FileStorageService;
import kz.shymkent.smartcity.filestorage.infrastructure.SecureUploadValidator;
import java.io.ByteArrayInputStream;
import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.InputStream;
import java.util.UUID;

/** BR-CMP-07 (max 5 attachments/complaint) is enforced by a DB trigger
 *  ({@code complaint.enforce_attachment_limit}, see V2 migration) -- this use case
 *  translates that trigger's {@code check_violation} into a friendly 409 instead of
 *  letting it fall through to {@code GlobalExceptionHandler}'s generic 500. */
@Service
public class UploadAttachmentUseCase {

    private final ComplaintRepository complaintRepository;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final SecureUploadValidator validator;
    private final TransactionTemplate tx;

    public UploadAttachmentUseCase(ComplaintRepository complaintRepository, AttachmentRepository attachmentRepository,
                                    FileStorageService fileStorageService, SecureUploadValidator validator, TransactionTemplate tx) {
        this.complaintRepository = complaintRepository;
        this.attachmentRepository = attachmentRepository;
        this.fileStorageService = fileStorageService;
        this.validator = validator;
        this.tx = tx;
    }

    public UUID upload(UUID complaintId, InputStream content, long sizeBytes, String fileName, String contentType, UUID uploadedBy,
                       java.util.function.Consumer<Complaint> authorize) {
        // Network scanner I/O can take 20 seconds: do not hold a JDBC connection while waiting.
        var checked = validator.check(content, sizeBytes, fileName, contentType);
        return tx.execute(status -> {
            Complaint complaint = complaintRepository.findForUpdate(complaintId)
                    .orElseThrow(() -> new ResourceNotFoundException("Complaint not found."));
            authorize.accept(complaint);
            if (complaint.getStatus().isTerminal()) throw new ConflictException("The complaint is finished, files can no longer be added.");
            if (uploadedBy != null && attachmentRepository.uploadedSince(uploadedBy, java.time.Instant.now().minus(java.time.Duration.ofDays(1)))
                    + checked.bytes().length > 100L * 1024 * 1024) {
                throw new ConflictException("Daily upload limit reached.");
            }
            String storageKey = fileStorageService.store(new ByteArrayInputStream(checked.bytes()), checked.bytes().length,
                    checked.safeName(), checked.contentType());
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        public void afterCompletion(int outcome) {
                            if (outcome == STATUS_ROLLED_BACK) fileStorageService.delete(storageKey);
                        }
                    });
            Attachment attachment = new Attachment(complaint.getId(), checked.safeName(), checked.contentType(),
                    checked.bytes().length, storageKey, uploadedBy);
            try {
                attachmentRepository.saveAndFlush(attachment);
            } catch (DataIntegrityViolationException e) {
                throw new ConflictException("This complaint already has the maximum of 5 attachments.");
            }
            return attachment.getId();
        });
    }
}
