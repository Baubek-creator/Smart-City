package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.complaint.domain.ComplaintStatus;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.shared.dto.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class ListComplaintsUseCase {

    private final ComplaintRepository complaintRepository;

    public ListComplaintsUseCase(ComplaintRepository complaintRepository) {
        this.complaintRepository = complaintRepository;
    }

    public PageResponse<ComplaintSummary> mine(UUID citizenId, Pageable pageable) {
        return PageResponse.of(complaintRepository.findByCitizenIdOrderByCreatedAtDesc(citizenId, pageable), c -> ComplaintSummary.from(c).forResident());
    }

    /** Staff queue. {@code departmentId == null} means "citywide" (city executives /
     *  administrators, per BR-DASH scoping); {@code status == null} means "any status". */
    public PageResponse<ComplaintSummary> queue(UUID departmentId, ComplaintStatus status, Pageable pageable) {
        if (departmentId != null && status != null) {
            return PageResponse.of(complaintRepository.findByDepartmentIdAndStatusOrderByCreatedAtDesc(departmentId, status, pageable),
                    ComplaintSummary::from);
        }
        if (departmentId != null) {
            return PageResponse.of(complaintRepository.findByDepartmentIdOrderByCreatedAtDesc(departmentId, pageable), ComplaintSummary::from);
        }
        if (status != null) {
            return PageResponse.of(complaintRepository.findByStatusOrderByCreatedAtDesc(status, pageable), ComplaintSummary::from);
        }
        return PageResponse.of(complaintRepository.findAllByOrderByCreatedAtDesc(pageable), ComplaintSummary::from);
    }
}
