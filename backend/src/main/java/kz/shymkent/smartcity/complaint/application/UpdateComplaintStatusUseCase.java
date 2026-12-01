package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import kz.shymkent.smartcity.complaint.domain.StatusHistoryEntry;
import kz.shymkent.smartcity.complaint.domain.event.ComplaintReassignedEvent;
import kz.shymkent.smartcity.complaint.domain.event.ComplaintStatusChangedEvent;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.complaint.infrastructure.StatusHistoryRepository;
import kz.shymkent.smartcity.referencedata.infrastructure.DepartmentRepository;
import kz.shymkent.smartcity.shared.event.DomainEventPublisher;
import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import kz.shymkent.smartcity.shared.security.DepartmentAccessPolicy;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Staff triage. History, the linked task and notifications change in the same transaction. */
@Service
public class UpdateComplaintStatusUseCase {

    private final ComplaintRepository complaintRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final DomainEventPublisher eventPublisher;
    private final ApplicationEventPublisher appEvents;
    private final DepartmentRepository departments;
    private final DepartmentAccessPolicy access;

    public UpdateComplaintStatusUseCase(ComplaintRepository complaintRepository, StatusHistoryRepository statusHistoryRepository,
                                        DomainEventPublisher eventPublisher, ApplicationEventPublisher appEvents,
                                        DepartmentRepository departments, DepartmentAccessPolicy access) {
        this.complaintRepository = complaintRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.eventPublisher = eventPublisher;
        this.appEvents = appEvents;
        this.departments = departments;
        this.access = access;
    }

    @Transactional
    public void updateStatus(UUID complaintId, ComplaintStatus newStatus, String note, UUID changedBy) {
        Complaint complaint = load(complaintId);
        access.requireDepartment(complaint.getDepartmentId());
        if (complaint.getStatus() == newStatus) throw new ConflictException("The complaint already has this status.");
        apply(complaint, newStatus, note, changedBy);
    }

    /** Called when the linked task moved. Task access was already checked by the task module. */
    @Transactional
    public void followTask(UUID complaintId, ComplaintStatus target, String note, UUID changedBy) {
        Complaint complaint = load(complaintId);
        if (complaint.getStatus().canTransitionTo(target)) apply(complaint, target, note, changedBy);
    }

    private void apply(Complaint complaint, ComplaintStatus target, String note, UUID changedBy) {
        ComplaintStatus previous = complaint.getStatus();
        complaint.transitionTo(target, note);
        complaintRepository.save(complaint);
        statusHistoryRepository.save(new StatusHistoryEntry(complaint.getId(), previous, target, note, changedBy));
        eventPublisher.publish(new ComplaintStatusChangedEvent(complaint.getId(), complaint.getReferenceNumber(),
                complaint.getCitizenId(), previous, target));
    }

    @Transactional
    public void reassignDepartment(UUID complaintId, UUID departmentId, UUID changedBy, String note) {
        Complaint complaint = load(complaintId);
        access.requireDepartmentHead(complaint.getDepartmentId());
        if (departments.findById(departmentId).filter(d -> !d.isArchived()).isEmpty()) {
            throw new ValidationException("Select an existing department.");
        }
        ComplaintStatus previous = complaint.getStatus();
        complaint.reassignDepartment(departmentId);
        complaintRepository.save(complaint);
        statusHistoryRepository.save(new StatusHistoryEntry(complaintId, previous, complaint.getStatus(),
                note != null && !note.isBlank() ? note : "Reassigned to a different department.", changedBy));
        appEvents.publishEvent(new ComplaintReassignedEvent(complaintId, departmentId, changedBy));
    }

    private Complaint load(UUID id) {
        return complaintRepository.findForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Complaint not found."));
    }
}
