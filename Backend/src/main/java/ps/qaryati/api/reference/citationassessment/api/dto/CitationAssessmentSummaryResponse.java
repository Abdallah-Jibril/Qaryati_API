package ps.qaryati.api.reference.citationassessment.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.reference.citationassessment.api.CitationAssessmentController;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of citation assessment summary.
 *
 * @param citationId the source citation ID
 * @param requestId the content request ID
 * @param villageId the village ID
 * @param contentChangeId the content change ID ID
 * @param source the source supplied to this operation
 * @param pageNumber the page number supplied to this operation
 * @param sectionName the section name supplied to this operation
 * @param referenceNote the reference note supplied to this operation
 * @param evidenceStatus the state of the citation evidence
 * @param createdAt the created at supplied to this operation
 */
public record CitationAssessmentSummaryResponse(
        UUID citationId,
        UUID requestId,
        UUID villageId,
        UUID contentChangeId,
        SourceSummaryResponse source,
        String pageNumber,
        String sectionName,
        String referenceNote,
        EvidenceStatus evidenceStatus,
        Instant createdAt)
{
    /**
     * Builds navigation links for the citation assessment summary response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("self", ApiNavigation.item(CitationAssessmentController.class, citationId));
    }
}
