package ps.qaryati.api.visitor.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.visitor.geography.village.api.VillageNavigation;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of village summary.
 *
 * @param id the identifier of the requested record
 * @param arabicName the arabic name supplied to this operation
 * @param englishName the english name supplied to this operation
 * @param governorateId the governorate ID used to scope the operation
 * @param latitude the published latitude in decimal degrees, if available
 * @param longitude the published longitude in decimal degrees, if available
 */
public record VillageSummaryResponse(
        UUID id,
        String arabicName,
        String englishName,
        UUID governorateId,
        BigDecimal latitude,
        BigDecimal longitude
) {
    /**
     * Builds navigation links for the village summary response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links() {
        return Map.of("self", VillageNavigation.details(id));
    }
}
