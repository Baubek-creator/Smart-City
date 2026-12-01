package kz.shymkent.smartcity.complaint.domain.event;

import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import kz.shymkent.smartcity.shared.event.AbstractDomainEvent;

import java.util.UUID;

/** Published AFTER_COMMIT by {@code UpdateComplaintStatusUseCase}. Consumed by the
 *  notification module (Phase 12, still a logging stub) to tell the citizen their
 *  complaint moved forward. */
public final class ComplaintStatusChangedEvent extends AbstractDomainEvent {

    private final UUID complaintId;
    private final String referenceNumber;
    private final UUID citizenId;
    private final ComplaintStatus fromStatus;
    private final ComplaintStatus toStatus;

    public ComplaintStatusChangedEvent(UUID complaintId, String referenceNumber, UUID citizenId,
                                        ComplaintStatus fromStatus, ComplaintStatus toStatus) {
        this.complaintId = complaintId;
        this.referenceNumber = referenceNumber;
        this.citizenId = citizenId;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
    }

    public UUID complaintId() { return complaintId; }
    public String referenceNumber() { return referenceNumber; }
    public UUID citizenId() { return citizenId; }
    public ComplaintStatus fromStatus() { return fromStatus; }
    public ComplaintStatus toStatus() { return toStatus; }
}
