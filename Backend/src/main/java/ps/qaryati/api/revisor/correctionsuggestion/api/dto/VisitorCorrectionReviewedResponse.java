package ps.qaryati.api.revisor.correctionsuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * A recorded decision on a visitor correction.
 *
 * @param suggestionId the original correction suggestion
 * @param villageId the village affected by the suggestion
 * @param status the resulting suggestion status
 * @param fieldName the field addressed by the suggestion
 * @param currentValue the field value after the decision
 * @param reviewedBy the Revisor who recorded the decision
 * @param reviewedAt when the decision was recorded
 * @param note the supplied approval comment or rejection reason
 * @param links navigation available after the decision
 */
public record VisitorCorrectionReviewedResponse(
        UUID suggestionId, UUID villageId, SuggestionStatus status, String fieldName, String currentValue,
        UUID reviewedBy, Instant reviewedAt, String note, @JsonProperty("_links") Map<String, ApiLink> links) {}
