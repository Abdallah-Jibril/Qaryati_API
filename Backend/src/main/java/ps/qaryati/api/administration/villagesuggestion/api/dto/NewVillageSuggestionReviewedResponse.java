package ps.qaryati.api.administration.villagesuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of new village suggestion reviewed.
 *
 * @param suggestionId the visitor suggestion ID
 * @param decision the decision supplied to this operation
 * @param status the status used for validation or filtering
 * @param reviewedAt the reviewed at supplied to this operation
 * @param rejectionReason the rejection reason supplied to this operation
 * @param assignedEditorId the assigned editor ID ID
 * @param draftRequestId the draft request ID ID
 * @param villageId the village ID
 * @param links the links supplied to this operation
 */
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
