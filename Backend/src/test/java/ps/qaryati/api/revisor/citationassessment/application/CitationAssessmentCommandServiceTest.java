package ps.qaryati.api.revisor.citationassessment.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.revisor.citationassessment.api.dto.AssessCitationRequest;
import ps.qaryati.api.revisor.citationassessment.api.dto.CitationAssessmentDetailResponse;
import ps.qaryati.api.revisor.citationassessment.infrastructure.*;
import ps.qaryati.api.reference.source.domain.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import ps.qaryati.api.reference.source.infrastructure.CitationAssessmentHistoryRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.ReviewCycleRepository;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import ps.qaryati.api.editor.villagedraft.domain.ReviewCycle;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CitationAssessmentCommandServiceTest
{
    private final SourceCitationRepository citations = mock(SourceCitationRepository.class);
    private final CitationAssessmentQueryRepository queries = mock(CitationAssessmentQueryRepository.class);
    private final CitationAssessmentMapper mapper = mock(CitationAssessmentMapper.class);
    private final AuditLogWriter audit = mock(AuditLogWriter.class);
    private final VillageContentRequestRepository requests = mock(VillageContentRequestRepository.class);
    private final ReviewCycleRepository cycles = mock(ReviewCycleRepository.class);
    private final CitationAssessmentHistoryRepository history = mock(CitationAssessmentHistoryRepository.class);
    private final UUID revisor = UUID.randomUUID(), citationId = UUID.randomUUID();
    private CitationAssessmentCommandService service;

    @BeforeEach void setUp()
    {
        service = new CitationAssessmentCommandService(citations, queries, mapper, audit,
                requests, cycles, history);
        when(history.recordAssessment(any(), any(), any(), any())).thenReturn(1);
    }

    @Test void editorSelectedRevisorForActiveCycleCanAssess()
    {
        SourceCitation citation = citation();
        when(citations.findByIdForUpdate(citationId)).thenReturn(Optional.of(citation));
        setupContext(context(revisor, "PENDING_REVIEW"));
        CitationAssessmentRow row = mock(CitationAssessmentRow.class);
        when(queries.findAssignedById(revisor, citationId)).thenReturn(Optional.of(row));
        CitationAssessmentDetailResponse detail = mock(CitationAssessmentDetailResponse.class);
        when(mapper.toDetail(row)).thenReturn(detail);
        service.assess(revisor, citationId, new AssessCitationRequest(EvidenceStatus.ACCEPTED, null), "correlation");
        assertEquals(EvidenceStatus.ACCEPTED, citation.getEvidenceStatus());
        verify(citations).saveAndFlush(citation);
        verify(audit).write(any(), any(), any(), any());
    }

    @Test void revisorNotSelectedForActiveCycleCannotAssess()
    {
        prepare(citation(), context(UUID.randomUUID(), "PENDING_REVIEW"));
        AssessCitationRequest request = new AssessCitationRequest(EvidenceStatus.ACCEPTED, null);
        assertThrows(CitationAssessmentAuthorizationException.class,
                () -> service.assess(revisor, citationId, request, "correlation"));
        verify(citations, never()).saveAndFlush(any());
    }

    @Test void requestMustBePendingReview()
    {
        prepare(citation(), context(revisor, "DRAFT"));
        AssessCitationRequest request = new AssessCitationRequest(EvidenceStatus.ACCEPTED, null);
        assertEquals("QRY-REF-006", assertThrows(CitationAssessmentStateException.class,
                () -> service.assess(revisor, citationId, request, "correlation")).getCode());
    }

    @Test void missingCitationIsReported()
    {
        setupContext(context(revisor, "PENDING_REVIEW"));
        when(citations.findByIdForUpdate(citationId)).thenReturn(Optional.empty());
        AssessCitationRequest request = new AssessCitationRequest(EvidenceStatus.ACCEPTED, null);
        assertThrows(CitationAssessmentNotFoundException.class,
                () -> service.assess(revisor, citationId, request, "correlation"));
    }

    @Test void reassessmentIsRejected()
    {
        SourceCitation citation = citation();
        citation.assess(EvidenceStatus.ACCEPTED, revisor, null, Instant.now());
        prepare(citation, context(revisor, "PENDING_REVIEW"));
        AssessCitationRequest request = new AssessCitationRequest(EvidenceStatus.REJECTED, "No support");
        assertEquals("QRY-REF-007", assertThrows(CitationAssessmentStateException.class,
                () -> service.assess(revisor, citationId, request, "correlation")).getCode());
    }

    @Test void rejectsCycleClosedAfterTheRequestWasLocated()
    {
        var context = context(revisor, "PENDING_REVIEW");
        prepare(citation(), context);
        ReviewCycle closed = mock(ReviewCycle.class);
        when(closed.getStatus()).thenReturn("WITHDRAWN");
        when(cycles.findLockedByRequestIdAndCycleNumber(context.requestId(), 1))
                .thenReturn(Optional.of(closed));

        AssessCitationRequest assessment = new AssessCitationRequest(EvidenceStatus.ACCEPTED, null);
        assertEquals("QRY-REF-006", assertThrows(CitationAssessmentStateException.class,
                () -> service.assess(revisor, citationId, assessment, "trace")).getCode());
        verify(citations, never()).saveAndFlush(any());
    }

    @Test void rejectsReviewerChangedWhileWaitingForTheCycleLock()
    {
        var context = context(revisor, "PENDING_REVIEW");
        prepare(citation(), context);
        ReviewCycle reassigned = mock(ReviewCycle.class);
        when(reassigned.getStatus()).thenReturn("IN_REVIEW");
        when(reassigned.getReviewerId()).thenReturn(UUID.randomUUID());
        when(cycles.findLockedByRequestIdAndCycleNumber(context.requestId(), 1))
                .thenReturn(Optional.of(reassigned));

        AssessCitationRequest assessment = new AssessCitationRequest(EvidenceStatus.ACCEPTED, null);
        assertThrows(CitationAssessmentAuthorizationException.class,
                () -> service.assess(revisor, citationId, assessment, "trace"));
        verify(citations, never()).saveAndFlush(any());
    }

    @Test void rejectsWhenTheFrozenCitationCannotBeRecorded()
    {
        prepare(citation(), context(revisor, "PENDING_REVIEW"));
        when(history.recordAssessment(any(), any(), any(), any())).thenReturn(0);

        AssessCitationRequest assessment = new AssessCitationRequest(EvidenceStatus.ACCEPTED, null);
        assertEquals("QRY-REF-006", assertThrows(CitationAssessmentStateException.class,
                () -> service.assess(revisor, citationId, assessment, "trace")).getCode());
        verify(citations).saveAndFlush(any());
        verifyNoInteractions(audit);
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(value = EvidenceStatus.class, names = "PENDING")
    void onlyAcceptanceAndRejectionAreValidDecisions(EvidenceStatus decision)
    {
        AssessCitationRequest request = new AssessCitationRequest(decision, null);
        assertEquals("QRY-REF-004", assertThrows(CitationAssessmentStateException.class,
                () -> service.assess(revisor, citationId, request, "correlation")).getCode());
        verifyNoInteractions(citations, audit);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void rejectionRequiresMeaningfulNote(String note)
    {
        AssessCitationRequest request = new AssessCitationRequest(EvidenceStatus.REJECTED, note);
        assertEquals("QRY-REF-005", assertThrows(CitationAssessmentStateException.class,
                () -> service.assess(revisor, citationId, request, "correlation")).getCode());
        verifyNoInteractions(citations);
    }

    private void prepare(SourceCitation citation, CitationAssessmentContext context)
    {
        when(citations.findByIdForUpdate(citationId)).thenReturn(Optional.of(citation));
        setupContext(context);
    }

    private void setupContext(CitationAssessmentContext context)
    {
        when(queries.findContext(citationId)).thenReturn(Optional.of(context));
        VillageContentRequest root = mock(VillageContentRequest.class);
        when(root.getId()).thenReturn(context.requestId());
        when(root.getCurrentReviewCycle()).thenReturn(1);
        when(requests.findLockedById(context.requestId())).thenReturn(Optional.of(root));
        ReviewCycle cycle = mock(ReviewCycle.class);
        when(cycle.getStatus()).thenReturn("IN_REVIEW");
        when(cycle.getReviewerId()).thenReturn(revisor);
        when(cycle.getId()).thenReturn(UUID.randomUUID());
        when(cycles.findLockedByRequestIdAndCycleNumber(context.requestId(), 1))
                .thenReturn(Optional.of(cycle));
    }
    private static SourceCitation citation() { return new SourceCitation(UUID.randomUUID(), UUID.randomUUID(), null, null, null); }
    private static CitationAssessmentContext context(UUID reviewer, String status)
    { return new CitationAssessmentContext(UUID.randomUUID(), UUID.randomUUID(), status, reviewer); }
}
