package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import kz.shymkent.smartcity.complaint.domain.StatusHistoryEntry;
import kz.shymkent.smartcity.complaint.domain.event.ComplaintStatusChangedEvent;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.complaint.infrastructure.StatusHistoryRepository;
import kz.shymkent.smartcity.shared.event.DomainEventPublisher;
import kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Staff-only complaint triage (mini-project #1). Every transition is recorded in
 *  {@code complaint.status_history} in the same transaction as the status change itself,
 *  and {@link ComplaintStatusChangedEvent} is published AFTER_COMMIT for the (currently
 *  stub) notification module to pick up. */
@Service
public class UpdateComplaintStatusUseCase {

    private final ComplaintRepository complaintRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final DomainEventPublisher eventPublisher;
    private final DepartmentAccessPolicy access;

    public UpdateComplaintStatusUseCase(ComplaintRepository complaintRepository, StatusHistoryRepository statusHistoryRepository,
                                         DomainEventPublisher eventPublisher, DepartmentAccessPolicy access) {
        this.complaintRepository = complaintRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.eventPublisher = eventPublisher;
        this.access = access;
    }

    @Transactional
    public void updateStatus(UUID complaintId, ComplaintStatus newStatus, String note, UUID changedBy) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found."));
        access.requireDepartment(complaint.getDepartmentId());
        ComplaintStatus previousStatus = complaint.getStatus();

        if (newStatus == ComplaintStatus.RESOLVED) {
            complaint.resolve(note);
        } else if (newStatus == ComplaintStatus.REJECTED) {
            complaint.reject(note);
        } else {
            complaint.changeStatus(newStatus);
        }
        complaintRepository.save(complaint);

        statusHistoryRepository.save(new StatusHistoryEntry(complaintId, previousStatus, newStatus, note, changedBy));

        if (previousStatus != newStatus) {
            eventPublisher.publish(new ComplaintStatusChangedEvent(complaintId, complaint.getReferenceNumber(),
                    complaint.getCitizenId(), previousStatus, newStatus));
        }
    }

    @Transactional
    public void reassignDepartment(UUID complaintId, UUID departmentId, UUID changedBy, String note) {
        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found."));
        access.requireDepartmentHead(complaint.getDepartmentId());
        complaint.reassignDepartment(departmentId);
        complaintRepository.save(complaint);
        statusHistoryRepository.save(new StatusHistoryEntry(complaintId, complaint.getStatus(), complaint.getStatus(),
                note != null ? note : "Reassigned to a different department.", changedBy));
    }
}
