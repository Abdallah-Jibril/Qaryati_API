package ps.qaryati.api.administration.villagesuggestion.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;

/**
 * Filters and pagination for new village suggestion search queries.
 *
 * @param status the status used for validation or filtering
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 */
public record NewVillageSuggestionSearchRequest(
        SuggestionStatus status,
        @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size
)
{
    /**
     * Creates a new village suggestion search request from the supplied values.
     *
     * @param status the status used for validation or filtering
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public NewVillageSuggestionSearchRequest
    {
        status = status == null ? SuggestionStatus.SUBMITTED : status;
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
