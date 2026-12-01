package kz.shymkent.smartcity.complaint.infrastructure;

import kz.shymkent.smartcity.complaint.domain.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {
    List<Attachment> findByComplaintIdOrderByCreatedAtAsc(UUID complaintId);
    @org.springframework.data.jpa.repository.Query("select coalesce(sum(a.sizeBytes), 0) from Attachment a where a.uploadedBy = :user and a.createdAt > :since")
    long uploadedSince(@org.springframework.data.repository.query.Param("user") UUID user, @org.springframework.data.repository.query.Param("since") java.time.Instant since);

    long countByComplaintId(UUID complaintId);
}
