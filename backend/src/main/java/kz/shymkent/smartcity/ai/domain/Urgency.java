package kz.shymkent.smartcity.ai.domain;

/** Suggested urgency for a newly submitted complaint (mini-project #7, AI auto-analysis).
 *  Advisory only -- staff can always override when triaging (see complaint.application.
 *  UpdateComplaintStatusUseCase); this never blocks submission. */
public enum Urgency {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}
