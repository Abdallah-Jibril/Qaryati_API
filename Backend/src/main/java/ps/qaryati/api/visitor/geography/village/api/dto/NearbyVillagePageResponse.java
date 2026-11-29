package ps.qaryati.api.visitor.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Page of nearby village results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param links the links supplied to this operation
 */
public record NearbyVillagePageResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    /**
     * Published village summary with its straight-line distance from the selected center.
     *
     * @param id the identifier of the requested record
     * @param arabicName the arabic name supplied to this operation
     * @param englishName the english name supplied to this operation
     * @param governorateId the governorate ID used to scope the operation
     * @param latitude the latitude in decimal degrees
     * @param longitude the longitude in decimal degrees
     * @param distanceKm the distance kilometers supplied to this operation
     * @param links the links supplied to this operation
     */
    public record Item(
            UUID id,
            String arabicName,
            String englishName,
            UUID governorateId,
            BigDecimal latitude,
            BigDecimal longitude,
            BigDecimal distanceKm,
            @JsonProperty("_links") Map<String, ApiLink> links
    )
    {
    }
}
