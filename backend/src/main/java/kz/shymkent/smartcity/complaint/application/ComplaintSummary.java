package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;

import java.time.Instant;
import java.util.UUID;

/** Row shape for list/queue views (citizen "my complaints", staff queue). Deliberately
 *  carries raw {@code categoryId}/{@code departmentId} rather than resolved codes/names --
 *  the frontend already has to fetch {@code /api/reference-data/*} once to populate the
 *  submit form's dropdowns, and joins list rows against that small, cached lookup
 *  client-side instead of this endpoint doing a per-row join server-side. */
public record ComplaintSummary(
        UUID id,
        String referenceNumber,
        String title,
        ComplaintStatus status,
        UUID categoryId,
        UUID departmentId,
        UUID districtId,
        boolean anonymous,
        Short rating,
        Instant createdAt,
        Instant updatedAt,
        Instant slaDueAt,
        String urgency,
        boolean possibleDuplicate
) {
    public ComplaintSummary forResident() {
        return new ComplaintSummary(id, referenceNumber, title, status, categoryId, departmentId, districtId, anonymous, rating,
                createdAt, updatedAt, slaDueAt, null, false);
    }

    public static ComplaintSummary from(Complaint c) {
        return new ComplaintSummary(c.getId(), c.getReferenceNumber(), c.getTitle(), c.getStatus(),
                c.getCategoryId(), c.getDepartmentId(), c.getDistrictId(), c.getCitizenId() == null,
                c.getRating(), c.getCreatedAt(), c.getUpdatedAt(),
                c.getSlaDueAt(), c.getAiUrgency(), c.getDuplicateOfId() != null);
    }
}
