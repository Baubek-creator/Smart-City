package kz.shymkent.smartcity.appointment.infrastructure;

import kz.shymkent.smartcity.appointment.domain.TimeSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, UUID> {
    boolean existsByServiceIdAndStaffIdIsNullAndStartsAtLessThanAndEndsAtGreaterThan(UUID serviceId, Instant end, Instant start);
    List<TimeSlot> findByServiceIdAndStartsAtBetweenOrderByStartsAtAsc(UUID serviceId, Instant from, Instant to);
    List<TimeSlot> findByStaffIdAndStartsAtBetweenOrderByStartsAtAsc(UUID staffId, Instant from, Instant to);
}
