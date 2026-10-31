package ps.qaryati.api.contribution.visitorsuggestion.api.dto;

import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;

import java.util.UUID;

public record SuggestionSubmittedResponse(
        UUID id,
        SuggestionStatus status
) {
}