package ps.qaryati.api.admin.villagesuggestion.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.visitor.contribution.domain.VillageProposal;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of new village suggestions.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param links the links supplied to this operation
 */
public record NewVillageSuggestionsResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    /**
     * Submitted suggestion and the review action available to an administrator.
     *
     * @param suggestionId the visitor suggestion ID
     * @param status the status used for validation or filtering
     * @param governorateId the governorate ID used to scope the operation
     * @param suggestedArabicName the suggested arabic name supplied to this operation
     * @param suggestedEnglishName the suggested english name supplied to this operation
     * @param sourceType the source type supplied to this operation
     * @param sourceValue the source value supplied to this operation
     * @param sourceTitle the source title supplied to this operation
     * @param locationDescription the location description supplied to this operation
     * @param latitude the latitude in decimal degrees
     * @param longitude the longitude in decimal degrees
     * @param explanation the explanation supplied to this operation
     * @param submittedAt the submitted at supplied to this operation
     * @param reviewedAt the reviewed at supplied to this operation
     * @param rejectionReason the rejection reason supplied to this operation
     * @param visitorDetails extended details supplied by the visitor
     * @param wikidataEvidence separate external evidence
     * @param links the links supplied to this operation
     */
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
            VillageProposal visitorDetails,
            WikidataEvidence wikidataEvidence,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) @JsonProperty("_links") Map<String, ApiLink> links
    )
    {
    }
}
