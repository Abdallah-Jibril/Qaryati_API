package ps.qaryati.api.visitor.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.visitor.geography.village.api.VillageNavigation;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of village details.
 *
 * @param id the identifier of the requested record
 * @param governorateId the governorate ID used to scope the operation
 * @param arabicName the arabic name supplied to this operation
 * @param englishName the english name supplied to this operation
 * @param latitude the latitude in decimal degrees
 * @param longitude the longitude in decimal degrees
 * @param nameOrigin the name origin supplied to this operation
 * @param locationDescription the location description supplied to this operation
 * @param elevationMeters the elevation meters supplied to this operation
 * @param landAreaDunams the land area dunams supplied to this operation
 * @param historicalOverview the historical overview supplied to this operation
 * @param localAuthorityName the local authority name supplied to this operation
 * @param localAuthorityType the local authority type supplied to this operation
 * @param highlights the published landmarks, heritage, activities and public facilities
 */
public record VillageDetailsResponse(
        UUID id,
        UUID governorateId,
        String arabicName,
        String englishName,
        BigDecimal latitude,
        BigDecimal longitude,
        String nameOrigin,
        String locationDescription,
        BigDecimal elevationMeters,
        BigDecimal landAreaDunams,
        String historicalOverview,
        String localAuthorityName,
        String localAuthorityType,
        VillageHighlights highlights
) {
    /**
     * Builds navigation links for the village details response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links() {
        ApiLink self = VillageNavigation.details(id);
        ApiLink timeline = VillageNavigation.timeline(id);
        if (latitude == null || longitude == null) {
            return Map.of("self", self, "timeline", timeline);
        }
        var search = new NearbyVillageRequest(id, null, null, null, null, null);
        return Map.of("self", self, "timeline", timeline, "nearby", VillageNavigation.nearby(search, search.page()));
    }
}
