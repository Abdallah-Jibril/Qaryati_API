package ps.qaryati.api.revisor.correctionsuggestion.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;

/**
 * Validated filters for the revisor's visitor correction queue.
 *
 * @param status the suggestion status to list
 * @param page the zero-based page index
 * @param size the maximum number of suggestions per page
 */
public record VisitorCorrectionSearchRequest(
        SuggestionStatus status,
        @Min(0) @Max(MAX_PAGE) Integer page,
        @Min(1) @Max(100) Integer size)
{
    public static final int MAX_PAGE = 10000;

    /**
     * Applies the default view of newly submitted suggestions.
     *
     * @param status the optional status filter
     * @param page the optional page index
     * @param size the optional page size
     */
    public VisitorCorrectionSearchRequest
    {
        status = status == null ? SuggestionStatus.SUBMITTED : status;
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
