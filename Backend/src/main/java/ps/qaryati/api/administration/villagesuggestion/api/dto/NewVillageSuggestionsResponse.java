package ps.qaryati.api.administration.villagesuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record NewVillageSuggestionsResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(
            UUID suggestionId,
            SuggestionStatus status,
            UUID governorateId,
            String suggestedArabicName,
            String suggestedEnglishName,
            SuggestionSourceType sourceType,
            String sourceValue,
            String sourceTitle,
            String locationDescription,
            BigDecimal latitude,
            BigDecimal longitude,
            String explanation,
            Instant submittedAt,
            Instant reviewedAt,
            String rejectionReason,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) @JsonProperty("_links") Map<String, ApiLink> links
    )
    {
    }
}
