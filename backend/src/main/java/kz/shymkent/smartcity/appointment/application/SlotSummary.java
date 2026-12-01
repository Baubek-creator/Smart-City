package kz.shymkent.smartcity.appointment.application;

import kz.shymkent.smartcity.appointment.domain.TimeSlot;

import java.time.Instant;
import java.util.UUID;

public record SlotSummary(UUID id, UUID serviceId, UUID staffId, Instant startsAt, Instant endsAt, int capacity,
                           int bookedCount) {
    public static SlotSummary from(TimeSlot t) {
        return new SlotSummary(t.getId(), t.getServiceId(), t.getStaffId(), t.getStartsAt(), t.getEndsAt(),
                t.getCapacity(), t.getBookedCount());
    }
}
