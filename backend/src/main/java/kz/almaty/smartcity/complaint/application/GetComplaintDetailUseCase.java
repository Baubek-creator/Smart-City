package kz.almaty.smartcity.complaint.application;

import kz.almaty.smartcity.complaint.domain.Attachment;
import kz.almaty.smartcity.complaint.domain.Complaint;
import kz.almaty.smartcity.complaint.domain.StatusHistoryEntry;
import kz.almaty.smartcity.complaint.infrastructure.AttachmentRepository;
import kz.almaty.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.almaty.smartcity.complaint.infrastructure.StatusHistoryRepository;
import kz.almaty.smartcity.referencedata.infrastructure.CategoryRepository;
import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import kz.almaty.smartcity.shared.geo.GeoPoints;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GetComplaintDetailUseCase {

    private final ComplaintRepository complaintRepository;
    private final StatusHistoryRepository statusHistoryRepository;
    private final AttachmentRepository attachmentRepository;
    private final CategoryRepository categoryRepository;

    public GetComplaintDetailUseCase(ComplaintRepository complaintRepository, StatusHistoryRepository statusHistoryRepository,
                                     AttachmentRepository attachmentRepository, CategoryRepository categoryRepository) {
        this.complaintRepository = complaintRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.attachmentRepository = attachmentRepository;
        this.categoryRepository = categoryRepository;
    }

    public ComplaintDetail byId(UUID id) {
        return assemble(complaintRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Complaint not found.")));
    }

    /** The same view plus a duplicate hint. Residents never learn about other people's complaints. */
    public ComplaintDetail byIdForStaff(UUID id) {
        ComplaintDetail d = byId(id);
        String duplicate = complaintRepository.findById(id).map(Complaint::getDuplicateOfId)
                .flatMap(complaintRepository::findById).map(Complaint::getReferenceNumber).orElse(null);
        return duplicate == null ? d : new ComplaintDetail(d.id(), d.referenceNumber(), d.title(), d.description(), d.status(),
                d.categoryCode(), d.departmentId(), d.districtId(), d.latitude(), d.longitude(), d.addressText(),
                d.anonymous(), d.rating(), d.ratingComment(), d.resolutionNote(), d.createdAt(), d.updatedAt(), d.history(),
                d.attachments(), d.allowedStatuses(), d.slaDueAt(), d.urgency(), d.aiConfidence(), d.aiRationale(), duplicate, d.deletableAfter());
    }

    /** Public tracking lookup (no auth) -- BR-CMP-08. Deliberately restricted to
     *  complaints that were submitted anonymously ({@code citizenId == null}): a
     *  complaint tied to a real account must only be readable by that citizen (via
     *  {@code /api/complaints/mine}) or by staff (via the authenticated queue), never by
     *  anyone who merely knows or guesses the reference number. Same 404 either way, so
     *  this never reveals whether an identified complaint with that number exists. */
    public ComplaintDetail byReferenceNumber(String referenceNumber, String secretToken) {
        // References are enumerable. Require the unguessable tracking token before exposing
        // description, exact coordinates, status history, or attachment metadata.
        if (secretToken == null || secretToken.length() < 30 || secretToken.length() > 128)
            throw new ResourceNotFoundException("No complaint found with that reference and tracking token.");
        Complaint complaint = complaintRepository.findByReferenceNumber(referenceNumber)
                .filter(c -> c.getCitizenId() == null)
                .orElseThrow(() -> new ResourceNotFoundException("No complaint found with that reference and tracking token."));
        if (complaint.getAnonymousTrackingToken() == null || !java.security.MessageDigest.isEqual(
                secretToken.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                complaint.getAnonymousTrackingToken().getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new ResourceNotFoundException("No complaint found with that reference and tracking token.");
        }
        return assemble(complaint);
    }

    /** Anonymous citizens track their submission with the token handed back at
     *  submission time instead of a reference number (BR-CMP-08). */
    public ComplaintDetail byAnonymousTrackingToken(String token) {
        return assemble(complaintRepository.findByAnonymousTrackingToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("No complaint found for that tracking link.")));
    }

    /** Package-visible so {@code ComplaintController} can run its own owner-or-staff
     *  authorization check (same pattern as {@code AuthController.revokeSession}) before
     *  deciding whether to expose the full detail. */
    public Complaint loadEntity(UUID id) {
        return complaintRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Complaint not found."));
    }

    private ComplaintDetail assemble(Complaint c) {
        String categoryCode = categoryRepository.findById(c.getCategoryId()).map(cat -> cat.getCode()).orElse(null);
        Double lat = c.getGeolocation() != null ? GeoPoints.latitudeOf(c.getGeolocation()) : null;
        Double lng = c.getGeolocation() != null ? GeoPoints.longitudeOf(c.getGeolocation()) : null;

        var history = statusHistoryRepository.findByComplaintIdOrderByChangedAtAsc(c.getId()).stream()
                .map(this::toHistoryItem).toList();
        var attachments = attachmentRepository.findByComplaintIdOrderByCreatedAtAsc(c.getId()).stream()
                .map(this::toAttachmentItem).toList();

        return new ComplaintDetail(c.getId(), c.getReferenceNumber(), c.getTitle(), c.getDescription(), c.getStatus(),
                categoryCode, c.getDepartmentId(), c.getDistrictId(), lat, lng, c.getAddressText(),
                c.getCitizenId() == null, c.getRating(), c.getRatingComment(), c.getResolutionNote(),
                c.getCreatedAt(), c.getUpdatedAt(), history, attachments,
                c.getStatus().next().stream().filter(n -> n != kz.almaty.smartcity.complaint.domain.ComplaintStatus.ASSIGNED).sorted().toList(), c.getSlaDueAt(), c.getAiUrgency(), c.getAiConfidence(),
                c.getAiRationale(), null,
                kz.almaty.smartcity.complaint.domain.ComplaintRetention.deletableAfter(c.getStatus(),
                        history.isEmpty() ? c.getUpdatedAt() : history.getLast().changedAt()));
    }

    private ComplaintDetail.StatusHistoryItem toHistoryItem(StatusHistoryEntry e) {
        return new ComplaintDetail.StatusHistoryItem(e.getFromStatus(), e.getToStatus(), e.getNote(), e.getChangedAt());
    }

    private ComplaintDetail.AttachmentItem toAttachmentItem(Attachment a) {
        return new ComplaintDetail.AttachmentItem(a.getId(), a.getFileName(), a.getContentType(), a.getSizeBytes(), a.getCreatedAt());
    }
}
