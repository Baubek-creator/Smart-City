package kz.almaty.smartcity.complaint.infrastructure;

import kz.almaty.smartcity.complaint.domain.StatusHistoryEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StatusHistoryRepository extends JpaRepository<StatusHistoryEntry, UUID> {
    List<StatusHistoryEntry> findByComplaintIdOrderByChangedAtAsc(UUID complaintId);
}
