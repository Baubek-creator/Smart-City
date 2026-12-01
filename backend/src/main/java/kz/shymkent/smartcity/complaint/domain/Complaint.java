package kz.shymkent.smartcity.complaint.domain;

import jakarta.persistence.*;
import kz.shymkent.smartcity.shared.exception.ConflictException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.locationtech.jts.geom.Point;

import java.time.Instant;
import java.util.UUID;

/**
 * Maps to {@code complaint.complaints} (mini-project #1). Every foreign key
 * (citizen/category/department/district) is a plain {@link UUID} field, never a JPA
 * {@code @ManyToOne} -- those tables belong to other modules' schemas (identity, org),
 * and this codebase's module boundary rule is "reference another module's row by id,
 * never by cross-schema entity association" (see {@code SmartShymkentApplication}'s
 * class-level note). {@code referenceNumber} is generated explicitly in
 * {@code SubmitComplaintUseCase} via {@code shared.infrastructure.ReferenceCodeGenerator}
 * rather than relying on the column's DB-side {@code DEFAULT}, so the value is known
 * immediately without a post-insert refresh.
 */
@Entity
@Table(name = "complaints", schema = "complaint")
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "reference_number", nullable = false, unique = true, updatable = false)
    private String referenceNumber;

    @Column(name = "citizen_id")
    private UUID citizenId;

    @Column(name = "anonymous_tracking_token", unique = true)
    private String anonymousTrackingToken;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "department_id", nullable = false)
    private UUID departmentId;

    @Column(name = "district_id")
    private UUID districtId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ComplaintStatus status = ComplaintStatus.SUBMITTED;

    @Column(columnDefinition = "geography(Point,4326)")
    private Point geolocation;

    @Column(name = "address_text")
    private String addressText;

    @Column(name = "duplicate_of_id")
    private UUID duplicateOfId;

    private Short rating;

    @Column(name = "rating_comment")
    private String ratingComment;

    @Column(name = "resolution_note")
    private String resolutionNote;

    @Column(name = "sla_due_at")
    private Instant slaDueAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "ai_urgency")
    private String aiUrgency;

    @Column(name = "ai_confidence")
    private Double aiConfidence;

    @Column(name = "ai_method")
    private String aiMethod;

    @Column(name = "ai_rationale")
    private String aiRationale;

    protected Complaint() {
        // JPA
    }

    public Complaint(String referenceNumber, UUID citizenId, String anonymousTrackingToken, UUID categoryId,
                      UUID departmentId, UUID districtId, String title, String description,
                      Point geolocation, String addressText) {
        this.referenceNumber = referenceNumber;
        this.citizenId = citizenId;
        this.anonymousTrackingToken = anonymousTrackingToken;
        this.categoryId = categoryId;
        this.departmentId = departmentId;
        this.districtId = districtId;
        this.title = title;
        this.description = description;
        this.geolocation = geolocation;
        this.addressText = addressText;
    }

    /** The single way to change status: every caller goes through the transition table. */
    public void transitionTo(ComplaintStatus target, String note) {
        if (!status.canTransitionTo(target)) {
            throw new ConflictException("Complaint " + referenceNumber + " cannot move from " + status + " to " + target + ".");
        }
        if (target.requiresNote() && (note == null || note.isBlank())) {
            throw new ValidationException("A comment for the resident is required.");
        }
        this.status = target;
        if (target.requiresNote()) this.resolutionNote = note.trim();
    }

    public void reassignDepartment(UUID departmentId) {
        if (status.isTerminal()) throw new ConflictException("A finished complaint cannot be reassigned.");
        if (departmentId.equals(this.departmentId)) throw new ConflictException("The complaint is already in this department.");
        this.departmentId = departmentId;
        this.status = ComplaintStatus.UNDER_REVIEW;
    }

    public void recordAnalysis(String urgency, double confidence, String method, String rationale) {
        this.aiUrgency = urgency;
        this.aiConfidence = confidence;
        this.aiMethod = method;
        this.aiRationale = rationale;
    }

    /** BR-CMP-05: only permitted once resolved/closed -- also enforced by a DB CHECK
     *  constraint as a second line of defense. */
    public void rate(short rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new ValidationException("Rating must be between 1 and 5.");
        }
        if (!status.isTerminal() || status == ComplaintStatus.REJECTED) {
            throw new ValidationException("Only a resolved complaint can be rated.");
        }
        if (this.rating != null) throw new ConflictException("The complaint is already rated.");
        this.rating = rating;
        this.ratingComment = comment;
    }

    public void markDuplicateOf(UUID originalComplaintId) {
        this.duplicateOfId = originalComplaintId;
    }

    // --- getters ---
    public String getAiUrgency() { return aiUrgency; }
    public Double getAiConfidence() { return aiConfidence; }
    public String getAiMethod() { return aiMethod; }
    public String getAiRationale() { return aiRationale; }
    public UUID getId() { return id; }
    public String getReferenceNumber() { return referenceNumber; }
    public UUID getCitizenId() { return citizenId; }
    public String getAnonymousTrackingToken() { return anonymousTrackingToken; }
    public UUID getCategoryId() { return categoryId; }
    public UUID getDepartmentId() { return departmentId; }
    public UUID getDistrictId() { return districtId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public ComplaintStatus getStatus() { return status; }
    public Point getGeolocation() { return geolocation; }
    public String getAddressText() { return addressText; }
    public UUID getDuplicateOfId() { return duplicateOfId; }
    public Short getRating() { return rating; }
    public String getRatingComment() { return ratingComment; }
    public String getResolutionNote() { return resolutionNote; }
    public Instant getSlaDueAt() { return slaDueAt; }
    public void setSlaDueAt(Instant slaDueAt) { this.slaDueAt = slaDueAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
