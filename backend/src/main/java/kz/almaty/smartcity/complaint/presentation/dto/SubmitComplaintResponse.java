package kz.almaty.smartcity.complaint.presentation.dto;

import kz.almaty.smartcity.ai.application.ComplaintCategorySuggestion;
import kz.almaty.smartcity.complaint.application.SubmitComplaintUseCase;

import java.util.UUID;

public record SubmitComplaintResponse(
        UUID complaintId,
        String referenceNumber,
        String anonymousTrackingToken,
        String categoryCode,
        ComplaintCategorySuggestion aiSuggestion
) {
    public static SubmitComplaintResponse from(SubmitComplaintUseCase.SubmitResult r) {
        return new SubmitComplaintResponse(r.complaintId(), r.referenceNumber(), r.anonymousTrackingToken(),
                r.categoryCode(), r.aiSuggestion());
    }
}
