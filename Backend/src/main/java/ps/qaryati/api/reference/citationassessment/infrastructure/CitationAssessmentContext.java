package ps.qaryati.api.reference.citationassessment.infrastructure;

import java.util.UUID;

public record CitationAssessmentContext(
        UUID requestId,
        UUID villageId,
        String requestStatus,
        UUID activeCycleRevisorId)
{
}
