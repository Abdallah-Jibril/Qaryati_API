package ps.qaryati.api.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.geography.village.api.VillageNavigation;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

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
        String localAuthorityType
) {
    @JsonProperty("_links")
    public Map<String, ApiLink> links() {
        ApiLink self = VillageNavigation.details(id);
        if (latitude == null) {
            return Map.of("self", self);
        }
        var search = new NearbyVillageRequest(id, null, null, null, null, null);
        return Map.of("self", self, "nearby", VillageNavigation.nearby(search, search.page()));
    }
}
