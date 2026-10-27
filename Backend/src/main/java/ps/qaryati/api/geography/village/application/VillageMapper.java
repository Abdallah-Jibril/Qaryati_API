package ps.qaryati.api.geography.village.application;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;

public final class VillageMapper {

    private VillageMapper() {
    }

    public static VillageSummaryResponse toSummary(Village village) {
        return new VillageSummaryResponse(
                village.getId(),
                village.getArabicName(),
                village.getEnglishName(),
                village.getGovernorateId()
        );
    }

    public static VillageDetailsResponse toDetails(Village village) {
        return new VillageDetailsResponse(
                village.getId(),
                village.getGovernorateId(),
                village.getArabicName(),
                village.getEnglishName(),
                village.getLatitude(),
                village.getLongitude(),
                village.getNameOrigin(),
                village.getLocationDescription(),
                village.getElevationMeters(),
                village.getLandAreaDunams(),
                village.getHistoricalOverview(),
                village.getLocalAuthorityName(),
                village.getLocalAuthorityType()
        );
    }
}