package ps.qaryati.api.visitor.geography.village.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Radius and pagination for a search centered on a published village or coordinate pair.
 *
 * @param villageId the village ID
 * @param latitude the latitude in decimal degrees
 * @param longitude the longitude in decimal degrees
 * @param radiusKm the search radius in kilometers
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 */
public record NearbyVillageRequest(
        UUID villageId,
        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @DecimalMin("0.001") @DecimalMax("100") BigDecimal radiusKm,
        @Min(0) Integer page,
        @Min(1) @Max(100) Integer size
)
{
    private static final BigDecimal DEFAULT_RADIUS_KM = BigDecimal.TEN;

    /**
     * Creates a nearby village request from the supplied values.
     *
     * @param villageId the village ID
     * @param latitude the latitude in decimal degrees
     * @param longitude the longitude in decimal degrees
     * @param radiusKm the search radius in kilometers
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public NearbyVillageRequest
    {
        radiusKm = radiusKm == null ? DEFAULT_RADIUS_KM : radiusKm;
        page = page == null ? 0 : page;
        size = size == null ? 10 : size;
    }

    /**
     * Checks whether search center valid applies to the nearby village.
     *
     * @return whether the stated condition holds
     */
    @AssertTrue(message = "Provide either villageId or both latitude and longitude.")
    public boolean isSearchCenterValid()
    {
        if (villageId != null) {
            return latitude == null && longitude == null;
        }
        return latitude != null && longitude != null;
    }
}
