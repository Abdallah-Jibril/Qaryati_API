package ps.qaryati.api.revisor.citationassessment.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.revisor.citationassessment.api.dto.*;
import ps.qaryati.api.revisor.citationassessment.infrastructure.*;
import ps.qaryati.api.reference.source.domain.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import ps.qaryati.api.reference.source.infrastructure.CitationAssessmentHistoryRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.ReviewCycleRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.VillageContentRequestRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Locks an assigned citation before recording its one-time decision and corresponding audit event. */
@Service
@RequiredArgsConstructor
public class CitationAssessmentCommandService
{
    private final SourceCitationRepository citations;
    private final CitationAssessmentQueryRepository queries;
    private final CitationAssessmentMapper mapper;
    private final AuditLogWriter audit;
    private final VillageContentRequestRepository requests;
    private final ReviewCycleRepository cycles;
    private final CitationAssessmentHistoryRepository history;

    /**
     * Locks the citation, checks the active assignment and pending state, and records the evidence decision with its audit event.
     *
     * @param revisorId the authenticated revisor ID
     * @param citationId the source citation ID
     * @param request the request values validated before applying the operation
     * @param correlationId the correlation identifier for tracing the request
     * @return the resulting citation assessment detail response
     */
    @Transactional
    public CitationAssessmentDetailResponse assess(UUID revisorId, UUID citationId,
            AssessCitationRequest request, String correlationId)
    {
        validate(request);
        CitationAssessmentContext located = queries.findContext(citationId)
                .orElseThrow(CitationAssessmentNotFoundException::new);
        var contentRequest = requests.findLockedById(located.requestId())
                .orElseThrow(CitationAssessmentNotFoundException::new);
        var cycle = cycles.findLockedByRequestIdAndCycleNumber(
                contentRequest.getId(), contentRequest.getCurrentReviewCycle())
                .orElseThrow(CitationAssessmentNotFoundException::new);
        SourceCitation citation = citations.findByIdForUpdate(citationId)
                .orElseThrow(CitationAssessmentNotFoundException::new);
        CitationAssessmentContext context = queries.findContext(citationId)
                .orElseThrow(CitationAssessmentNotFoundException::new);
        if (!contentRequest.getId().equals(context.requestId()) || !"IN_REVIEW".equals(cycle.getStatus()))
            throw CitationAssessmentStateException.requestNotPendingReview();
        if (!"PENDING_REVIEW".equals(context.requestStatus()))
            throw CitationAssessmentStateException.requestNotPendingReview();
        CitationAssessmentQueryService.requireActiveCycleRevisor(context, revisorId);
        if (!revisorId.equals(cycle.getReviewerId()))
            throw new CitationAssessmentAuthorizationException();
        if (citation.getEvidenceStatus() != EvidenceStatus.PENDING)
            throw CitationAssessmentStateException.alreadyAssessed();

        Instant assessedAt = Instant.now();
        citation.assess(request.evidenceStatus(), revisorId, request.assessmentNote(), assessedAt);
        citations.saveAndFlush(citation);
        if (history.recordAssessment(cycle.getId(), citation, revisorId, assessedAt) != 1)
            throw CitationAssessmentStateException.requestNotPendingReview();
        audit.write(new AuditContext(revisorId, "REVISOR", context.villageId(), context.requestId(), correlationId),
                new AuditEvent("CONTENT_REQUEST_UPDATED", "SOURCE_CITATION", citationId, "CITATION_ASSESSED"),
                Map.of("evidenceStatus", EvidenceStatus.PENDING),
                Map.of("evidenceStatus", citation.getEvidenceStatus(), "assessedAt", assessedAt));

        return queries.findAssignedById(revisorId, citationId).map(mapper::toDetail)
                .orElseThrow(CitationAssessmentNotFoundException::new);
    }

    /**
     * Checks the input against the citation assessment rules.
     *
     * @param request the request values validated before applying the operation
     */
    private static void validate(AssessCitationRequest request)
    {
        if (request.evidenceStatus() == null || request.evidenceStatus() == EvidenceStatus.PENDING)
            throw CitationAssessmentStateException.invalidDecision();
        if (request.evidenceStatus() == EvidenceStatus.REJECTED
                && (request.assessmentNote() == null || request.assessmentNote().isBlank()))
            throw CitationAssessmentStateException.missingRejectionNote();
    }
}
