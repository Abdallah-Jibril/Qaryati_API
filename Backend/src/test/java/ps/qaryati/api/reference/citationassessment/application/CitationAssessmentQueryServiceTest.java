package ps.qaryati.api.reference.citationassessment.application;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import ps.qaryati.api.reference.citationassessment.api.dto.*;
import ps.qaryati.api.reference.citationassessment.infrastructure.*;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CitationAssessmentQueryServiceTest
{
    private final CitationAssessmentQueryRepository repository = mock(CitationAssessmentQueryRepository.class);
    private final CitationAssessmentMapper mapper = mock(CitationAssessmentMapper.class);
    private final CitationAssessmentQueryService service = new CitationAssessmentQueryService(repository, mapper);
    private final UUID revisor = UUID.randomUUID(), citation = UUID.randomUUID();

    @Test void selectedRevisorQueueUsesStatusFilter()
    {
        CitationAssessmentRow row = mock(CitationAssessmentRow.class);
        when(repository.findAssigned(revisor, EvidenceStatus.REJECTED, 1, 10))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(1, 10), 11));
        CitationAssessmentSummaryResponse summary = mock(CitationAssessmentSummaryResponse.class);
        when(mapper.toSummary(row)).thenReturn(summary);
        var response = service.list(revisor, new CitationAssessmentSearchRequest(EvidenceStatus.REJECTED, 1, 10));
        assertAll(() -> assertEquals(1, response.content().size()), () -> assertEquals(11, response.totalElements()));
    }

    @Test void editorSelectedRevisorForActiveCycleCanReadDetail()
    {
        when(repository.findContext(citation)).thenReturn(Optional.of(
                new CitationAssessmentContext(UUID.randomUUID(), UUID.randomUUID(), "PENDING_REVIEW", revisor)));
        CitationAssessmentRow row = mock(CitationAssessmentRow.class);
        when(repository.findAssignedById(revisor, citation)).thenReturn(Optional.of(row));
        var detail = mock(CitationAssessmentDetailResponse.class);
        when(mapper.toDetail(row)).thenReturn(detail);
        assertSame(detail, service.get(revisor, citation));
    }

    @Test void revisorNotSelectedForActiveCycleCannotReadDetail()
    {
        when(repository.findContext(citation)).thenReturn(Optional.of(
                new CitationAssessmentContext(UUID.randomUUID(), UUID.randomUUID(), "PENDING_REVIEW", UUID.randomUUID())));
        assertThrows(CitationAssessmentAuthorizationException.class, () -> service.get(revisor, citation));
    }

    @Test void assignedRevisorCannotReadAssessmentForAClosedRequest()
    {
        when(repository.findContext(citation)).thenReturn(Optional.of(
                new CitationAssessmentContext(UUID.randomUUID(), UUID.randomUUID(), "CLOSED", revisor)));

        CitationAssessmentStateException exception = assertThrows(CitationAssessmentStateException.class,
                () -> service.get(revisor, citation));
        assertEquals("QRY-REF-006", exception.getCode());
        verify(repository, never()).findAssignedById(revisor, citation);
    }
}
