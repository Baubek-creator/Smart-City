package kz.shymkent.smartcity.complaint.presentation.dto;

import kz.shymkent.smartcity.ai.application.ComplaintCategorySuggestion;
import kz.shymkent.smartcity.complaint.application.SubmitComplaintUseCase;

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
