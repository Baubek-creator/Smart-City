package kz.almaty.smartcity.complaint.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ComplaintRetentionTest {

    private final Instant now = Instant.parse("2026-12-02T10:00:00Z");

    @Test
    void activeComplaintsAreNeverDeletable() {
        for (ComplaintStatus status : new ComplaintStatus[]{ComplaintStatus.SUBMITTED, ComplaintStatus.UNDER_REVIEW,
                ComplaintStatus.ASSIGNED, ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED}) {
            assertNull(ComplaintRetention.deletableAfter(status, now.minus(Duration.ofDays(400))), status.name());
            assertFalse(ComplaintRetention.deletable(status, now.minus(Duration.ofDays(400)), now), status.name());
        }
    }

    @Test
    void finishedComplaintsBecomeDeletableAfterNinetyDays() {
        Instant closed = now.minus(Duration.ofDays(89));
        assertFalse(ComplaintRetention.deletable(ComplaintStatus.CLOSED, closed, now));
        assertEquals(closed.plus(Duration.ofDays(90)), ComplaintRetention.deletableAfter(ComplaintStatus.CLOSED, closed));
        assertTrue(ComplaintRetention.deletable(ComplaintStatus.CLOSED, now.minus(Duration.ofDays(90)), now));
        assertTrue(ComplaintRetention.deletable(ComplaintStatus.REJECTED, now.minus(Duration.ofDays(200)), now));
    }
}
