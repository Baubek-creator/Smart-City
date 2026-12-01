package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.shared.exception.ForbiddenException;
import kz.shymkent.smartcity.shared.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** BR-CMP-05: only the citizen who filed the complaint can rate it, and only once it is
 *  resolved -- the entity-level check in {@link Complaint#rate} is backed by a DB CHECK
 *  constraint as a second line of defense. */
@Service
public class RateComplaintUseCase {

    private final ComplaintRepository complaintRepository;

    public RateComplaintUseCase(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    @Transactional
    public void rate(UUID complaintId, UUID citizenId, short rating, String comment) {
        Complaint complaint = complaintRepository.findForUpdate(complaintId)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found."));
        if (complaint.getCitizenId() == null || !complaint.getCitizenId().equals(citizenId)) {
            throw new ForbiddenException("You can only rate your own complaints.");
        }
        complaint.rate(rating, comment);
        complaintRepository.save(complaint);
    }
}
