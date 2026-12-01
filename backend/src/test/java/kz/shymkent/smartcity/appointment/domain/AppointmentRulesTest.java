package kz.shymkent.smartcity.appointment.domain;

import kz.shymkent.smartcity.shared.exception.ConflictException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AppointmentRulesTest {

    private static final Instant START = Instant.parse("2026-12-10T05:00:00Z");
    private static final Instant END = START.plusSeconds(1800);

    private static Appointment booked() {
        return new Appointment(UUID.randomUUID(), UUID.randomUUID(), "APT-1");
    }

    @Test
    void visitCannotBeClosedDaysBefore() {
        var early = START.minusSeconds(5 * 86400);
        assertThrows(ConflictException.class, () -> booked().checkIn(START, END, early));
        assertThrows(ConflictException.class, () -> booked().markNoShow(START, START.plusSeconds(60)));
        var a = booked();
        a.checkIn(START, END, START.minusSeconds(600));
        assertThrows(ConflictException.class, () -> a.complete(START, START.minusSeconds(60)));
    }

    @Test
    void normalVisit() {
        var a = booked();
        a.checkIn(START, END, START.minusSeconds(600));
        a.complete(START, START.plusSeconds(60));
        assertEquals(AppointmentStatus.COMPLETED, a.getStatus());
        assertThrows(ConflictException.class, () -> a.cancel(START, START.minusSeconds(60)));
    }

    @Test
    void startedVisitCannotBeCancelled() {
        assertThrows(ConflictException.class, () -> booked().cancel(START, START));
        var a = booked();
        a.cancel(START, START.minusSeconds(60));
        assertEquals(AppointmentStatus.CANCELLED, a.getStatus());
    }
}
