package ps.qaryati.api.administration.villagesuggestion.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;

public record NewVillageSuggestionSearchRequest(
        SuggestionStatus status,
        @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size
)
{
    public NewVillageSuggestionSearchRequest
    {
        status = status == null ? SuggestionStatus.SUBMITTED : status;
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
