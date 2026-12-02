package kz.almaty.smartcity.complaint.application;

import kz.almaty.smartcity.complaint.domain.ComplaintStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read model assembled by {@link GetComplaintDetailUseCase} -- returned directly as the
 *  HTTP response body by {@code ComplaintController} (same convention as
 *  {@code user.application.UserProfile}), so there is no separate presentation-layer
 *  response DTO duplicating these fields. */
public record ComplaintDetail(
        UUID id,
        String referenceNumber,
        String title,
        String description,
        ComplaintStatus status,
        String categoryCode,
        UUID departmentId,
        UUID districtId,
        Double latitude,
        Double longitude,
        String addressText,
        boolean anonymous,
        Short rating,
        String ratingComment,
        String resolutionNote,
        Instant createdAt,
        Instant updatedAt,
        List<StatusHistoryItem> history,
        List<AttachmentItem> attachments,
        List<ComplaintStatus> allowedStatuses,
        Instant slaDueAt,
        String urgency,
        Double aiConfidence,
        String aiRationale,
        String duplicateOfReference,
        /** From when an administrator may delete it; null while it is still being handled. Staff only. */
        Instant deletableAfter
) {
    /** Triage data is for staff. */
    public ComplaintDetail forResident() {
        return new ComplaintDetail(id, referenceNumber, title, description, status, categoryCode, departmentId, districtId, latitude,
                longitude, addressText, anonymous, rating, ratingComment, resolutionNote, createdAt, updatedAt, history, attachments,
                List.of(), slaDueAt, null, null, null, null, null);
    }

    public record StatusHistoryItem(ComplaintStatus fromStatus, ComplaintStatus toStatus, String note, Instant changedAt) {
    }

    public record AttachmentItem(UUID id, String fileName, String contentType, long sizeBytes, Instant createdAt) {
    }
}
