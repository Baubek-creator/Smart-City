package kz.shymkent.smartcity.complaint.application;

import kz.shymkent.smartcity.ai.application.CategorizeComplaintUseCase;
import kz.shymkent.smartcity.ai.application.ComplaintCategorySuggestion;
import kz.shymkent.smartcity.ai.domain.Urgency;
import kz.shymkent.smartcity.complaint.domain.Complaint;
import kz.shymkent.smartcity.complaint.domain.event.ComplaintCreatedEvent;
import kz.shymkent.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.shymkent.smartcity.referencedata.domain.Category;
import kz.shymkent.smartcity.referencedata.infrastructure.CategoryRepository;
import kz.shymkent.smartcity.shared.event.DomainEventPublisher;
import kz.shymkent.smartcity.shared.exception.ApplicationException;
import kz.shymkent.smartcity.shared.exception.ValidationException;
import kz.shymkent.smartcity.shared.geo.GeoPoints;
import kz.shymkent.smartcity.shared.infrastructure.ReferenceCodeGenerator;
import org.locationtech.jts.geom.Point;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * Mini-project #1 (core) + #7 (AI auto-analysis): a citizen -- or an anonymous visitor,
 * per BR-CMP-08 -- submits a complaint. If they don't pick a category themselves, this
 * calls {@link CategorizeComplaintUseCase} (the {@code ai} module) synchronously to
 * suggest one before the row is ever written, so the complaint is never left half-routed.
 */
@Service
public class SubmitComplaintUseCase {

    private final ComplaintRepository complaintRepository;
    private final CategoryRepository categoryRepository;
    private final CategorizeComplaintUseCase categorizeComplaintUseCase;
    private final ReferenceCodeGenerator referenceCodeGenerator;
    private final DomainEventPublisher eventPublisher;
    private final TransactionTemplate tx;
    private final kz.shymkent.smartcity.referencedata.application.CityLocator cityLocator;
    private final kz.shymkent.smartcity.referencedata.application.SlaPolicyLookup slaPolicies;

    public SubmitComplaintUseCase(ComplaintRepository complaintRepository, CategoryRepository categoryRepository,
                                   CategorizeComplaintUseCase categorizeComplaintUseCase,
                                   ReferenceCodeGenerator referenceCodeGenerator, DomainEventPublisher eventPublisher, TransactionTemplate tx,
                                   kz.shymkent.smartcity.referencedata.application.CityLocator cityLocator,
                                   kz.shymkent.smartcity.referencedata.application.SlaPolicyLookup slaPolicies) {
        this.cityLocator = cityLocator;
        this.slaPolicies = slaPolicies;
        this.complaintRepository = complaintRepository;
        this.categoryRepository = categoryRepository;
        this.categorizeComplaintUseCase = categorizeComplaintUseCase;
        this.referenceCodeGenerator = referenceCodeGenerator;
        this.eventPublisher = eventPublisher;
        this.tx = tx;
    }

    public SubmitResult submit(Command command) {
        String title = requireNonBlank(command.title(), "Title is required.");
        String description = requireNonBlank(command.description(), "Description is required.");

        if ((command.latitude() == null) != (command.longitude() == null)) {
            throw new ValidationException("Both latitude and longitude are required.");
        }
        UUID district = command.districtId();
        if (command.latitude() != null) district = cityLocator.districtAt(command.latitude(), command.longitude());
        else if (district != null) cityLocator.requireDistrict(district);
        final UUID districtId = district;

        ComplaintCategorySuggestion aiSuggestion = null;
        String categoryCode = command.categoryCode();
        if (categoryCode == null || categoryCode.isBlank()) {
            aiSuggestion = categorizeComplaintUseCase.suggest(title, description);
            categoryCode = aiSuggestion.categoryCode();
        }

        final String selectedCategory = categoryCode;
        final ComplaintCategorySuggestion suggestion = aiSuggestion;
        return tx.execute(status -> persist(command, title, description, selectedCategory, suggestion, districtId));
    }

    private SubmitResult persist(Command command, String title, String description, String categoryCode,
                                 ComplaintCategorySuggestion aiSuggestion, UUID districtId) {
        Category category = categoryRepository.findByCode(categoryCode)
                .or(() -> categoryRepository.findByCode("OTHER"))
                .orElseThrow(() -> new ApplicationException("REFERENCE_DATA_MISSING",
                        "No complaint category is configured on this server.", HttpStatus.INTERNAL_SERVER_ERROR));

        UUID departmentId = category.getDefaultDepartmentId();
        if (departmentId == null) {
            throw new ApplicationException("REFERENCE_DATA_MISSING",
                    "Category " + category.getCode() + " has no default department configured.", HttpStatus.INTERNAL_SERVER_ERROR);
        }

        Point geolocation = null;
        if (command.latitude() != null && command.longitude() != null) {
            geolocation = GeoPoints.of(command.latitude(), command.longitude());
        } else if (category.isRequiresGeolocation()) {
            throw new ValidationException("This category requires a location on the map.");
        }

        UUID citizenId = command.citizenId();
        String anonymousToken = citizenId == null ? trackingToken() : null;
        String referenceNumber = referenceCodeGenerator.next("CMP");

        Complaint complaint = new Complaint(referenceNumber, citizenId, anonymousToken, category.getId(),
                departmentId, districtId, title, description, geolocation, command.addressText());
        complaint.setSlaDueAt(slaPolicies.dueAt(category.getId(), departmentId, java.time.Instant.now()));
        if (aiSuggestion != null) {
            complaint.recordAnalysis(aiSuggestion.urgency().name(), aiSuggestion.confidence(), aiSuggestion.method(),
                    aiSuggestion.rationale());
        }
        if (geolocation != null) {
            complaintRepository.findNearbyOpen(category.getId(), command.latitude(), command.longitude())
                    .ifPresent(complaint::markDuplicateOf);
        }
        complaintRepository.save(complaint);

        eventPublisher.publish(new ComplaintCreatedEvent(complaint.getId(), referenceNumber, title, description,
                citizenId, category.getId(), departmentId, districtId, complaint.getSlaDueAt()));

        Urgency urgency = aiSuggestion != null ? aiSuggestion.urgency() : null;
        return new SubmitResult(complaint.getId(), referenceNumber, anonymousToken, category.getCode(), urgency, aiSuggestion);
    }

    private static String trackingToken() {
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(message);
        }
        return value.trim();
    }

    public record Command(UUID citizenId, String categoryCode, String title, String description, Double latitude,
                           Double longitude, String addressText, UUID districtId) {
    }

    public record SubmitResult(UUID complaintId, String referenceNumber, String anonymousTrackingToken,
                                String categoryCode, Urgency aiSuggestedUrgency, ComplaintCategorySuggestion aiSuggestion) {
    }
}
