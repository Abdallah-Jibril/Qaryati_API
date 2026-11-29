package ps.qaryati.api.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.geography.village.api.VillageNavigation;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

public record VillageSummaryResponse(
        UUID id,
        String arabicName,
        String englishName,
        UUID governorateId
) {
    @JsonProperty("_links")
    public Map<String, ApiLink> links() {
        return Map.of("self", VillageNavigation.details(id));
    }
}