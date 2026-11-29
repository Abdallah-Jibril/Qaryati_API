package ps.qaryati.api.reference.citationassessment.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.reference.citationassessment.api.dto.*;
import ps.qaryati.api.reference.citationassessment.infrastructure.*;
import java.util.UUID;

/** Reads citation assessment records within the caller’s applicable scope. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CitationAssessmentQueryService
{
    private final CitationAssessmentQueryRepository repository;
    private final CitationAssessmentMapper mapper;

    /**
     * Lists matching citation assessment records for the request.
     *
     * @param revisorId the authenticated revisor ID
     * @param search the filters and pagination selected by the caller
     * @return the resulting citation assessment page response
     */
    public CitationAssessmentPageResponse list(UUID revisorId, CitationAssessmentSearchRequest search)
    {
        var page = repository.findAssigned(revisorId, search.status(), search.page(), search.size());
        return new CitationAssessmentPageResponse(page.getContent().stream().map(mapper::toSummary).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    /**
     * Reads the selected citation assessment record.
     *
     * @param revisorId the authenticated revisor ID
     * @param citationId the source citation ID
     * @return the resulting citation assessment detail response
     */
    public CitationAssessmentDetailResponse get(UUID revisorId, UUID citationId)
    {
        CitationAssessmentContext context = repository.findContext(citationId)
                .orElseThrow(CitationAssessmentNotFoundException::new);
        requireActiveCycleRevisor(context, revisorId);
        if (!"PENDING_REVIEW".equals(context.requestStatus()))
            throw CitationAssessmentStateException.requestNotPendingReview();
        return repository.findAssignedById(revisorId, citationId).map(mapper::toDetail)
                .orElseThrow(CitationAssessmentNotFoundException::new);
    }

    /**
     * Requires the staff member to be the revisor assigned to the active cycle.
     *
     * @param context the caller, target, and tracing data for the operation
     * @param revisorId the authenticated revisor ID
     */
    static void requireActiveCycleRevisor(CitationAssessmentContext context, UUID revisorId)
    {
        if (!revisorId.equals(context.activeCycleRevisorId()))
            throw new CitationAssessmentAuthorizationException();
    }
}
