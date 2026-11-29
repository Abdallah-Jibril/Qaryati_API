package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceCitationSnapshot;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The submitted content and sources for a new village awaiting a decision.
 *
 * @param villageId the unpublished village ID
 * @param arabicName the village's Arabic name
 * @param englishName the village's English name
 * @param status the village's current publication status
 * @param originSuggestionId the originating visitor suggestion, if still present
 * @param preparedByEditorId the assigned editor, if still present
 * @param requestId the content request ID used to record a decision
 * @param reviewCycleId the cycle shown to the revisor
 * @param reviewStatus the current content request status
 * @param submittedAt the time the current cycle was submitted
 * @param contentSnapshot the immutable content submitted for review
 * @param sources the citations frozen with the submitted content
 * @param links navigation to the review and its available decisions
 */
public record NewVillageDraftReviewResponse(
        UUID villageId, String arabicName, String englishName, String status,
        UUID originSuggestionId, UUID preparedByEditorId, UUID requestId, UUID reviewCycleId,
        String reviewStatus, Instant submittedAt, ContentSnapshot contentSnapshot,
        List<SourceCitationSnapshot> sources, @JsonProperty("_links") Map<String, ApiLink> links) {}
