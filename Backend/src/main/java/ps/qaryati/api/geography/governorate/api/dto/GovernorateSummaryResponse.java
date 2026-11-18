package ps.qaryati.api.geography.governorate.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

public record GovernorateSummaryResponse(
        UUID id,
        String code,
        String arabicName,
        String englishName
)
{
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("villages", new ApiLink(
                "/api/v1/geography/villages?governorateId=" + id, "GET"
        ));
    }
}
