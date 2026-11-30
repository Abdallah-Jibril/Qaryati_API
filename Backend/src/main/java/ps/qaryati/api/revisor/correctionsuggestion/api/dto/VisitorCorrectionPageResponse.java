package ps.qaryati.api.revisor.correctionsuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A page of visitor correction suggestions with navigation.
 *
 * @param content the corrections on this page
 * @param page the zero-based page index
 * @param size the requested page size
 * @param totalElements the number of suggestions matching the filter
 * @param totalPages the number of matching pages
 * @param links the current and neighboring pages
 */
public record VisitorCorrectionPageResponse(List<Item> content, int page, int size, long totalElements,
                                           int totalPages, @JsonProperty("_links") Map<String, ApiLink> links)
{
    /**
     * The stored visitor proposal and the village value available for comparison.
     *
     * @param suggestionId the correction suggestion ID
     * @param status the current suggestion status
     * @param villageId the affected village
     * @param villageArabicName the village's Arabic name
     * @param villageEnglishName the village's English name
     * @param villageStatus the village's current publication status
     * @param fieldName the proposed field
     * @param currentValue the value in the catalog, as text, when present
     * @param proposedValue the correction submitted by the visitor
     * @param sourceType the type of supporting reference
     * @param sourceValue the supporting reference submitted by the visitor
     * @param sourceTitle the optional title of the reference
     * @param explanation the optional explanation of the correction
     * @param submittedAt when the suggestion entered the queue
     * @param reviewedAt the decision timestamp when available
     * @param rejectionReason the internal rejection explanation when available
     * @param links the available public village and pending review actions
     */
    public record Item(UUID suggestionId, SuggestionStatus status, UUID villageId, String villageArabicName,
                       String villageEnglishName, String villageStatus, String fieldName, String currentValue,
                       String proposedValue, SuggestionSourceType sourceType, String sourceValue, String sourceTitle,
                       String explanation, Instant submittedAt, Instant reviewedAt, String rejectionReason,
                       @JsonProperty("_links") Map<String, ApiLink> links) {}
}
