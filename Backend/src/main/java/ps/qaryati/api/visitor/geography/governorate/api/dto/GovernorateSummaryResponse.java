package ps.qaryati.api.visitor.geography.governorate.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/**
 * API representation of governorate summary.
 *
 * @param id the identifier of the requested record
 * @param code the code that identifies or verifies the record
 * @param arabicName the arabic name supplied to this operation
 * @param englishName the english name supplied to this operation
 */
public record GovernorateSummaryResponse(
        UUID id,
        String code,
        String arabicName,
        String englishName
)
{
    /**
     * Builds navigation links for the governorate summary response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("villages", new ApiLink(
                "/api/v1/geography/villages?governorateId=" + id, "GET"
        ));
    }
}
