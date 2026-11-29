package ps.qaryati.api.reference.citationassessment.infrastructure;

import java.util.UUID;

/**
 * Identifies the content request and active assignment that control citation access.
 *
 * @param requestId the content request ID
 * @param villageId the village ID
 * @param requestStatus the request status supplied to this operation
 * @param activeCycleRevisorId the active cycle revisor ID ID
 */
public record CitationAssessmentContext(
        UUID requestId,
        UUID villageId,
        String requestStatus,
        UUID activeCycleRevisorId)
{
}
