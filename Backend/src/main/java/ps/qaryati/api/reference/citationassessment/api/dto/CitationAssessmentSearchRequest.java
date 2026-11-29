package ps.qaryati.api.reference.citationassessment.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;

/**
 * Filters and pagination for citation assessment search queries.
 *
 * @param status the status used for validation or filtering
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 */
public record CitationAssessmentSearchRequest(
        EvidenceStatus status,
        @Min(0) @Max(CitationAssessmentSearchRequest.MAX_PAGE) Integer page,
        @Min(1) @Max(100) Integer size)
{
    public static final int MAX_PAGE = 10000;

    /**
     * Creates a citation assessment search request from the supplied values.
     *
     * @param status the status used for validation or filtering
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public CitationAssessmentSearchRequest
    {
        status = status == null ? EvidenceStatus.PENDING : status;
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
