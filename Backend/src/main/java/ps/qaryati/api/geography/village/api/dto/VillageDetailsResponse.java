package ps.qaryati.api.geography.village.api.dto;

import java.math.BigDecimal;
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
}