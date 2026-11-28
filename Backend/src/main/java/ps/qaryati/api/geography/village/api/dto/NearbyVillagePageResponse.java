package ps.qaryati.api.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record NearbyVillagePageResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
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
