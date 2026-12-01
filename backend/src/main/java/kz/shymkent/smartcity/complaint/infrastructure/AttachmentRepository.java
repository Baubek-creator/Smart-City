package kz.shymkent.smartcity.complaint.infrastructure;

import kz.shymkent.smartcity.complaint.domain.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {
    List<Attachment> findByComplaintIdOrderByCreatedAtAsc(UUID complaintId);
    long countByComplaintId(UUID complaintId);
}
