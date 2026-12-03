package ps.qaryati.api.visitor.geography.village.application;

import ps.qaryati.api.visitor.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.visitor.geography.village.domain.Village;

/** Maps village records into the response model. */
public final class VillageMapper {

    /** Initializes a village mapper. */
    private VillageMapper() {
    }

    /**
     * Maps the supplied village data to summary form.
     *
     * @param village the village supplied to this operation
     * @return the resulting village summary response
     */
    public static VillageSummaryResponse toSummary(Village village) {
        return new VillageSummaryResponse(
                village.getId(),
                village.getArabicName(),
                village.getEnglishName(),
                village.getGovernorateId(),
                village.getLatitude(),
                village.getLongitude()
        );
    }

    /**
     * Maps the supplied village data to details form.
     *
     * @param village the village supplied to this operation
     * @param highlights the visitor-facing places and activities recorded for the village
     * @return the resulting village details response
     */
    public static VillageDetailsResponse toDetails(Village village, VillageHighlights highlights) {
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
                village.getLocalAuthorityType(),
                highlights
        );
    }
}
