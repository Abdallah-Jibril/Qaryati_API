package ps.qaryati.api.reference.citationassessment.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

/**
 * Page of citation assessment results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param links the links supplied to this operation
 */
public record CitationAssessmentPageResponse(
        List<CitationAssessmentSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links)
{
    /**
     * Creates a citation assessment page response from the supplied values.
     *
     * @param content the content included in this operation
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @param totalElements the number of records that match the current filters
     * @param totalPages the number of pages for the current filters
     */
    public CitationAssessmentPageResponse(List<CitationAssessmentSummaryResponse> content, int page, int size,
            long totalElements, int totalPages)
    {
        this(content, page, size, totalElements, totalPages, Map.of());
    }

    /**
     * Returns the citation assessment page with the supplied links.
     *
     * @param navigation the navigation supplied to this operation
     * @return the resulting citation assessment page response
     */
    public CitationAssessmentPageResponse withLinks(Map<String, ApiLink> navigation)
    {
        return new CitationAssessmentPageResponse(content, page, size, totalElements, totalPages, navigation);
    }
}
