package ps.qaryati.api.contribution.visitorsuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

import java.util.UUID;

/**
 * API representation of suggestion submitted.
 *
 * @param id the identifier of the requested record
 * @param status the status used for validation or filtering
 * @param links the links supplied to this operation
 */
public record SuggestionSubmittedResponse(
        UUID id,
        SuggestionStatus status,
        @JsonProperty("_links") Map<String, ApiLink> links
) {
}
