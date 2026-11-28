package ps.qaryati.api.administration.villagesuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NewVillageSuggestionReviewedResponse(
        UUID suggestionId,
        ReviewNewVillageSuggestionRequest.Decision decision,
        SuggestionStatus status,
        Instant reviewedAt,
        String rejectionReason,
        UUID assignedEditorId,
        UUID draftRequestId,
        UUID villageId,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
