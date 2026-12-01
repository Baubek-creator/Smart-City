package kz.shymkent.smartcity.complaint.domain;

import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ComplaintTransitionTest {

    private static Complaint complaint(ComplaintStatus... path) {
        var c = new Complaint("CMP-1", UUID.randomUUID(), null, UUID.randomUUID(), UUID.randomUUID(), null, "t", "d", null, null);
        for (var s : path) c.transitionTo(s, "note");
        return c;
    }

    @Test
    void normalPathEndsClosed() {
        assertEquals(ComplaintStatus.CLOSED, complaint(ComplaintStatus.UNDER_REVIEW, ComplaintStatus.ASSIGNED,
                ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED, ComplaintStatus.CLOSED).getStatus());
    }

    @Test
    void rejectedIsFinal() {
        var c = complaint(ComplaintStatus.REJECTED);
        for (var s : ComplaintStatus.values()) assertThrows(ConflictException.class, () -> c.transitionTo(s, "note"));
    }

    @Test
    void cannotSkipWorkOrGoBack() {
        assertThrows(ConflictException.class, () -> complaint().transitionTo(ComplaintStatus.CLOSED, "x"));
        assertThrows(ConflictException.class, () -> complaint().transitionTo(ComplaintStatus.RESOLVED, "x"));
        assertThrows(ConflictException.class,
                () -> complaint(ComplaintStatus.IN_PROGRESS).transitionTo(ComplaintStatus.SUBMITTED, "x"));
        assertThrows(ConflictException.class,
                () -> complaint(ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED).transitionTo(ComplaintStatus.REJECTED, "x"));
    }

    @Test
    void decisionsNeedAComment() {
        assertThrows(ValidationException.class, () -> complaint().transitionTo(ComplaintStatus.REJECTED, " "));
        assertThrows(ValidationException.class,
                () -> complaint(ComplaintStatus.IN_PROGRESS).transitionTo(ComplaintStatus.RESOLVED, null));
    }

    @Test
    void reassignmentReturnsTheComplaintToReview() {
        var c = complaint(ComplaintStatus.IN_PROGRESS);
        c.reassignDepartment(UUID.randomUUID());
        assertEquals(ComplaintStatus.UNDER_REVIEW, c.getStatus());
        assertThrows(ConflictException.class, () -> c.reassignDepartment(c.getDepartmentId()));
        assertThrows(ConflictException.class, () -> complaint(ComplaintStatus.REJECTED).reassignDepartment(UUID.randomUUID()));
    }
}
