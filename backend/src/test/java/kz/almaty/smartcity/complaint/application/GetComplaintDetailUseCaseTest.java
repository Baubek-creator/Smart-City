package kz.almaty.smartcity.complaint.application;

import kz.almaty.smartcity.complaint.domain.Complaint;
import kz.almaty.smartcity.complaint.infrastructure.ComplaintRepository;
import kz.almaty.smartcity.complaint.infrastructure.AttachmentRepository;
import kz.almaty.smartcity.complaint.infrastructure.StatusHistoryRepository;
import kz.almaty.smartcity.referencedata.infrastructure.CategoryRepository;
import kz.almaty.smartcity.shared.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class GetComplaintDetailUseCaseTest {
    private final ComplaintRepository complaints=mock(ComplaintRepository.class);
    private final GetComplaintDetailUseCase useCase=new GetComplaintDetailUseCase(complaints,
        mock(StatusHistoryRepository.class),mock(AttachmentRepository.class),mock(CategoryRepository.class));
    @Test void referenceNumberAloneNeverDisclosesComplaint() {
        assertThrows(ResourceNotFoundException.class, () -> useCase.byReferenceNumber("CMP-00001",null));
        verifyNoInteractions(complaints);
    }
    @Test void wrongSecretTokenDoesNotDiscloseComplaint() {
        Complaint c=mock(Complaint.class);
        when(c.getCitizenId()).thenReturn(null);
        when(c.getAnonymousTrackingToken()).thenReturn("valid-secret-abcdefghijklmnopqrstuvwxyz");
        when(complaints.findByReferenceNumber("CMP-00001")).thenReturn(Optional.of(c));
        assertThrows(ResourceNotFoundException.class,
            () -> useCase.byReferenceNumber("CMP-00001","wrong-secret-abcdefghijklmnopqrstuvwxyz"));
    }
}
