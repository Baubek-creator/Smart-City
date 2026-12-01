package kz.shymkent.smartcity.complaint.domain;

/** Mirrors the {@code CHECK} constraint on {@code complaint.complaints.status}. */
public enum ComplaintStatus {
    SUBMITTED,
    UNDER_REVIEW,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    REJECTED,
    CLOSED;

    public boolean isTerminal() {
        return this == RESOLVED || this == REJECTED || this == CLOSED;
    }
}
