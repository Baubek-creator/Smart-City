package kz.shymkent.smartcity.complaint.domain;

import java.util.Set;

/** Mirrors the {@code CHECK} on {@code complaint.complaints.status} and owns the only transition table. */
public enum ComplaintStatus {
    SUBMITTED,
    UNDER_REVIEW,
    ASSIGNED,
    IN_PROGRESS,
    RESOLVED,
    REJECTED,
    CLOSED;

    public Set<ComplaintStatus> next() {
        return switch (this) {
            case SUBMITTED -> Set.of(UNDER_REVIEW, ASSIGNED, IN_PROGRESS, REJECTED);
            case UNDER_REVIEW -> Set.of(ASSIGNED, IN_PROGRESS, REJECTED);
            case ASSIGNED -> Set.of(IN_PROGRESS, REJECTED);
            case IN_PROGRESS -> Set.of(RESOLVED, REJECTED);
            case RESOLVED -> Set.of(CLOSED);
            case REJECTED, CLOSED -> Set.of();
        };
    }

    public boolean canTransitionTo(ComplaintStatus target) {
        return next().contains(target);
    }

    public boolean requiresNote() {
        return this == RESOLVED || this == REJECTED;
    }

    public boolean isTerminal() {
        return this == RESOLVED || this == REJECTED || this == CLOSED;
    }
}
