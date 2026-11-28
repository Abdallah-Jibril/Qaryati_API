package ps.qaryati.api.geography.village.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.math.BigDecimal;
import java.util.UUID;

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

    public NearbyVillageRequest
    {
        radiusKm = radiusKm == null ? DEFAULT_RADIUS_KM : radiusKm;
        page = page == null ? 0 : page;
        size = size == null ? 10 : size;
    }

    @AssertTrue(message = "Provide either villageId or both latitude and longitude.")
    public boolean isSearchCenterValid()
    {
        if (villageId != null) {
            return latitude == null && longitude == null;
        }
        return latitude != null && longitude != null;
    }
}
