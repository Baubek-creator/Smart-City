package kz.shymkent.smartcity.complaint.domain.event;

import kz.shymkent.smartcity.shared.event.AbstractDomainEvent;

import java.util.UUID;

/**
 * Published AFTER_COMMIT by {@code SubmitComplaintUseCase}. Consumed by
 * {@code task.application.ComplaintCreatedTaskListener} to auto-create exactly one
 * {@code task.tasks} row per complaint (mini-project #4) -- the whole reason
 * {@code task.tasks.complaint_id} is UNIQUE (see {@code V2__init_complaint_task.sql}) is
 * so that idempotency holds even if this event is ever redelivered.
 */
public final class ComplaintCreatedEvent extends AbstractDomainEvent {

    private final UUID complaintId;
    private final String referenceNumber;
    private final String title;
    private final String description;
    private final UUID citizenId;
    private final UUID categoryId;
    private final UUID departmentId;
    private final UUID districtId;
    private final java.time.Instant slaDueAt;

    public ComplaintCreatedEvent(UUID complaintId, String referenceNumber, String title, String description,
                                  UUID citizenId, UUID categoryId, UUID departmentId, UUID districtId, java.time.Instant slaDueAt) {
        this.complaintId = complaintId;
        this.referenceNumber = referenceNumber;
        this.title = title;
        this.description = description;
        this.citizenId = citizenId;
        this.categoryId = categoryId;
        this.departmentId = departmentId;
        this.districtId = districtId;
        this.slaDueAt = slaDueAt;
    }

    public UUID complaintId() { return complaintId; }
    public String referenceNumber() { return referenceNumber; }
    public String title() { return title; }
    public String description() { return description; }
    public UUID citizenId() { return citizenId; }
    public UUID categoryId() { return categoryId; }
    public UUID departmentId() { return departmentId; }
    public java.time.Instant slaDueAt() { return slaDueAt; }
    public UUID districtId() { return districtId; }
}
