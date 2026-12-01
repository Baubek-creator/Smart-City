package kz.shymkent.smartcity.appointment.infrastructure;

import kz.shymkent.smartcity.appointment.domain.Appointment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
    Optional<Appointment> findByReferenceCode(String referenceCode);
    Page<Appointment> findByCitizenIdOrderByBookedAtDesc(UUID citizenId, Pageable pageable);
    List<Appointment> findByTimeSlotIdIn(List<UUID> timeSlotIds);
}
