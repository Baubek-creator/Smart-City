package kz.almaty.smartcity.complaint.presentation;

import jakarta.validation.Valid;
import kz.almaty.smartcity.complaint.application.*;
import kz.almaty.smartcity.complaint.domain.Attachment;
import kz.almaty.smartcity.complaint.domain.Complaint;
import kz.almaty.smartcity.complaint.infrastructure.AttachmentRepository;
import kz.almaty.smartcity.complaint.presentation.dto.*;
import kz.almaty.smartcity.filestorage.application.FileStorageService;
import kz.almaty.smartcity.shared.dto.PageResponse;
import kz.almaty.smartcity.shared.exception.ForbiddenException;
import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import kz.almaty.smartcity.shared.security.CurrentUser;
import kz.almaty.smartcity.shared.security.DepartmentAccessPolicy;
import kz.almaty.smartcity.shared.security.Role;
import kz.almaty.smartcity.shared.security.UserPrincipal;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Optional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import kz.almaty.smartcity.complaint.domain.MalwareScanStatus;
import java.util.UUID;

/**
 * Mini-project #1 (Complaint Management). Submission (POST) is intentionally public --
 * BR-CMP-08 lets citizens report anonymously -- while everything staff-facing requires
 * an explicit role. Ownership checks for citizen-facing reads follow the same pattern as
 * {@code AuthController.revokeSession}: load the resource, then compare
 * {@code CurrentUser} against it, rather than trying to express "is the owner" in
 * {@code @PreAuthorize} SpEL.
 */
@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final SubmitComplaintUseCase submitComplaintUseCase;
    private final ListComplaintsUseCase listComplaintsUseCase;
    private final GetComplaintDetailUseCase getComplaintDetailUseCase;
    private final UpdateComplaintStatusUseCase updateComplaintStatusUseCase;
    private final RateComplaintUseCase rateComplaintUseCase;
    private final UploadAttachmentUseCase uploadAttachmentUseCase;
    private final AttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final DepartmentAccessPolicy departmentAccess;

    public ComplaintController(SubmitComplaintUseCase submitComplaintUseCase, ListComplaintsUseCase listComplaintsUseCase,
                                GetComplaintDetailUseCase getComplaintDetailUseCase,
                                UpdateComplaintStatusUseCase updateComplaintStatusUseCase,
                                RateComplaintUseCase rateComplaintUseCase, UploadAttachmentUseCase uploadAttachmentUseCase,
                                AttachmentRepository attachmentRepository, FileStorageService fileStorageService, DepartmentAccessPolicy departmentAccess) {
        this.submitComplaintUseCase = submitComplaintUseCase;
        this.listComplaintsUseCase = listComplaintsUseCase;
        this.getComplaintDetailUseCase = getComplaintDetailUseCase;
        this.updateComplaintStatusUseCase = updateComplaintStatusUseCase;
        this.rateComplaintUseCase = rateComplaintUseCase;
        this.uploadAttachmentUseCase = uploadAttachmentUseCase;
        this.attachmentRepository = attachmentRepository;
        this.fileStorageService = fileStorageService;
        this.departmentAccess = departmentAccess;
    }

    @PostMapping
    @PreAuthorize("permitAll()")
    public ResponseEntity<SubmitComplaintResponse> submit(@Valid @RequestBody SubmitComplaintRequest request) {
        UUID citizenId = CurrentUser.get().map(UserPrincipal::getUserId).orElse(null);
        var result = submitComplaintUseCase.submit(new SubmitComplaintUseCase.Command(citizenId, request.categoryCode(),
                request.title(), request.description(), request.latitude(), request.longitude(),
                request.addressText(), request.districtId()));
        return ResponseEntity.status(201).body(SubmitComplaintResponse.from(result));
    }

    @GetMapping("/track/{referenceNumber}")
    @PreAuthorize("permitAll()")
    public ComplaintDetail track(@PathVariable String referenceNumber,
                                 @RequestHeader(value="X-Complaint-Token",required=false) String token) {
        return getComplaintDetailUseCase.byReferenceNumber(referenceNumber, token).forResident();
    }

    @GetMapping("/track/anonymous")
    @PreAuthorize("permitAll()")
    public ComplaintDetail trackAnonymous(@RequestHeader(value="X-Complaint-Token", required=false) String token) {
        if (token == null || token.length() < 30 || token.length() > 128)
            throw new ResourceNotFoundException("No complaint found for that tracking token.");
        return getComplaintDetailUseCase.byAnonymousTrackingToken(token).forResident();
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CITIZEN')")
    public PageResponse<ComplaintSummary> mine(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return listComplaintsUseCase.mine(CurrentUser.requireUserId(), pageable(page, size));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public PageResponse<ComplaintSummary> queue(@RequestParam(required = false) kz.almaty.smartcity.complaint.domain.ComplaintStatus status,
                                                 @RequestParam(required = false) UUID departmentId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        UserPrincipal principal = CurrentUser.require();
        // City-wide roles may pass an explicit departmentId filter (or none, for "all");
        // department-scoped roles are always pinned to their own department regardless
        // of what the client sends, per BR-DASH scoping.
        UUID scope = (principal.getRole() == Role.CITY_EXECUTIVE || principal.getRole() == Role.SYSTEM_ADMINISTRATOR)
                ? departmentId
                : principal.requireDepartmentId();
        return listComplaintsUseCase.queue(scope, status, pageable(page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ComplaintDetail get(@PathVariable UUID id) {
        Complaint complaint = getComplaintDetailUseCase.loadEntity(id);
        authorizeView(complaint);
        return CurrentUser.require().getRole() == Role.CITIZEN
                ? getComplaintDetailUseCase.byId(id).forResident() : getComplaintDetailUseCase.byIdForStaff(id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Void> updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateStatusRequest request) {
        if (request.status() == kz.almaty.smartcity.complaint.domain.ComplaintStatus.ASSIGNED) {
            throw new kz.almaty.smartcity.shared.exception.ConflictException("Assign the task to an employee first.");
        }
        updateComplaintStatusUseCase.updateStatus(id, request.status(), request.note(), CurrentUser.requireUserId());
        return ResponseEntity.noContent().build();
    }

    private kz.almaty.smartcity.complaint.application.DeleteComplaintUseCase deleteComplaintUseCase;

    @org.springframework.beans.factory.annotation.Autowired
    void deleteUseCase(kz.almaty.smartcity.complaint.application.DeleteComplaintUseCase useCase) {
        this.deleteComplaintUseCase = useCase;
    }

    /** Old finished complaints only; everything else answers 409 (see ComplaintRetention). */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        deleteComplaintUseCase.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reassign")
    @PreAuthorize("hasAnyRole('DEPARTMENT_HEAD','SYSTEM_ADMINISTRATOR')")
    public ResponseEntity<Void> reassign(@PathVariable UUID id, @Valid @RequestBody ReassignDepartmentRequest request) {
        updateComplaintStatusUseCase.reassignDepartment(id, request.departmentId(), CurrentUser.requireUserId(), request.note());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/rating")
    @PreAuthorize("hasRole('CITIZEN')")
    public ResponseEntity<Void> rate(@PathVariable UUID id, @Valid @RequestBody RatingRequest request) {
        rateComplaintUseCase.rate(id, CurrentUser.requireUserId(), request.rating(), request.comment());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> uploadAttachment(@PathVariable UUID id,
                                                 @RequestHeader(value = "X-Complaint-Token", required = false) String anonymousToken,
                                                 @RequestParam("file") MultipartFile file) throws IOException {
        Complaint complaint = getComplaintDetailUseCase.loadEntity(id);
        authorizeView(complaint, anonymousToken);
        uploadAttachmentUseCase.upload(id, file.getInputStream(), file.getSize(), file.getOriginalFilename(),
                file.getContentType(), CurrentUser.get().map(UserPrincipal::getUserId).orElse(null), c -> authorizeView(c, anonymousToken));
        return ResponseEntity.status(201).build();
    }

    @GetMapping("/attachments/{attachmentId}")
    @PreAuthorize("permitAll()")
    public ResponseEntity<InputStreamResource> downloadAttachment(@PathVariable UUID attachmentId,
                  @RequestHeader(value = "X-Complaint-Token", required = false) String anonymousToken) {
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment not found."));
        Complaint complaint = getComplaintDetailUseCase.loadEntity(attachment.getComplaintId());
        authorizeView(complaint, anonymousToken);
        if (attachment.getMalwareScanStatus() != MalwareScanStatus.CLEAN) {
            throw new ForbiddenException("Attachment has not passed malware scanning.");
        }
        var stored = fileStorageService.retrieve(attachment.getStorageKey());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attachment\"")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new InputStreamResource(stored.content()));
    }

    /** Staff of any kind may view any complaint (triage needs this); a citizen may only
     *  view their own. Anonymous complaints are viewed via the token/reference-number
     *  tracking endpoints above, never by id. */
    private void authorizeView(Complaint complaint) { authorizeView(complaint, null); }

    private void authorizeView(Complaint complaint, String anonymousToken) {
        if (complaint.getCitizenId() == null && anonymousToken != null && anonymousToken.length() <= 128 &&
                complaint.getAnonymousTrackingToken() != null &&
                MessageDigest.isEqual(anonymousToken.getBytes(StandardCharsets.UTF_8),
                        complaint.getAnonymousTrackingToken().getBytes(StandardCharsets.UTF_8))) return;
        UserPrincipal principal = CurrentUser.require();
        if (principal.getRole() == Role.CITIZEN) {
            if (!principal.getUserId().equals(complaint.getCitizenId())) {
                throw new ForbiddenException("You do not have permission to view this complaint.");
            }
        } else departmentAccess.requireDepartment(complaint.getDepartmentId());
    }

    private Pageable pageable(int page, int size) {
        return PageRequest.of(Math.clamp(page, 0, 100_000), Math.min(Math.max(size, 1), 100));
    }
}
