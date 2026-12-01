package kz.shymkent.smartcity.appointment.application;

import kz.shymkent.smartcity.appointment.domain.TimeSlot;
import kz.shymkent.smartcity.appointment.infrastructure.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ListAvailableSlotsUseCase {

    private final TimeSlotRepository timeSlotRepository;

    public ListAvailableSlotsUseCase(TimeSlotRepository timeSlotRepository) {
        this.timeSlotRepository = timeSlotRepository;
    }

    public List<SlotSummary> availableForService(UUID serviceId, Instant from, Instant to) {
        return timeSlotRepository.findByServiceIdAndStartsAtBetweenOrderByStartsAtAsc(serviceId, from, to).stream()
                .filter(TimeSlot::hasCapacity)
                .map(SlotSummary::from)
                .toList();
    }
}
