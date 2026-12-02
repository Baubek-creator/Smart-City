package kz.almaty.smartcity.complaint.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/**
 * When a complaint may be deleted: only a finished one (closed or rejected) whose status last
 * changed at least {@link #KEEP_AFTER_FINISH} ago (the time comes from the status history).
 * Active and recently finished complaints stay, so a resident can still see the outcome.
 */
public final class ComplaintRetention {

    public static final Duration KEEP_AFTER_FINISH = Duration.ofDays(90);
    private static final Set<ComplaintStatus> FINISHED = Set.of(ComplaintStatus.CLOSED, ComplaintStatus.REJECTED);

    private ComplaintRetention() {
    }

    /** The moment deletion becomes possible, or null while the complaint is still being handled. */
    public static Instant deletableAfter(ComplaintStatus status, Instant statusChangedAt) {
        if (status == null || statusChangedAt == null || !FINISHED.contains(status)) return null;
        return statusChangedAt.plus(KEEP_AFTER_FINISH);
    }

    public static boolean deletable(ComplaintStatus status, Instant statusChangedAt, Instant now) {
        Instant from = deletableAfter(status, statusChangedAt);
        return from != null && !now.isBefore(from);
    }
}
