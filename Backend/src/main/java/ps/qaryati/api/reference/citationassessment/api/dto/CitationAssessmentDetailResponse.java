package ps.qaryati.api.reference.citationassessment.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpMethod;
import ps.qaryati.api.reference.citationassessment.api.CitationAssessmentController;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.review.reviewcycle.api.RevisorReviewQueueController;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;
import tools.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of citation assessment detail.
 *
 * @param citationId the source citation ID
 * @param requestId the content request ID
 * @param villageId the village ID
 * @param requestStatus the request status supplied to this operation
 * @param contentChangeId the content change ID ID
 * @param operation the operation supplied to this operation
 * @param targetType the target type supplied to this operation
 * @param targetRecordId the target record ID ID
 * @param fieldName the field name supplied to this operation
 * @param oldValue the old value supplied to this operation
 * @param newValue the new value supplied to this operation
 * @param source the source supplied to this operation
 * @param pageNumber the page number supplied to this operation
 * @param sectionName the section name supplied to this operation
 * @param referenceNote the reference note supplied to this operation
 * @param evidenceStatus the state of the citation evidence
 * @param assessedBy the assessed by ID
 * @param assessmentNote the assessment note supplied to this operation
 * @param assessedAt the assessed at supplied to this operation
 * @param createdAt the created at supplied to this operation
 * @param updatedAt the updated at supplied to this operation
 */
public record CitationAssessmentDetailResponse(
        UUID citationId,
        UUID requestId,
        UUID villageId,
        String requestStatus,
        UUID contentChangeId,
        String operation,
        String targetType,
        UUID targetRecordId,
        String fieldName,
        JsonNode oldValue,
        JsonNode newValue,
        SourceDetailResponse source,
        String pageNumber,
        String sectionName,
        String referenceNote,
        EvidenceStatus evidenceStatus,
        UUID assessedBy,
        String assessmentNote,
        Instant assessedAt,
        Instant createdAt,
        Instant updatedAt)
{
    /**
     * Builds citation and review links and exposes the assessment action only while the citation is pending.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        var route = ApiNavigation.route(CitationAssessmentController.class);
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("citations", ApiNavigation.get(route));
        links.put("self", ApiNavigation.item(CitationAssessmentController.class, citationId));
        links.put("reviewRequest", ApiNavigation.item(RevisorReviewQueueController.class, requestId));
        if (evidenceStatus == EvidenceStatus.PENDING)
        {
            String href = route.pathSegment(citationId.toString(), CitationAssessmentController.ASSESSMENT_SEGMENT)
                    .build().toUriString();
            links.put("assess", new ApiLink(href, HttpMethod.PUT.name()));
        }
        return links;
    }
}
