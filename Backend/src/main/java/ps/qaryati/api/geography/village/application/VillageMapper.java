package ps.qaryati.api.geography.village.application;

import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;

import java.util.Objects;

public final class VillageMapper
{
    private VillageMapper()
    {
    }

    public static VillageSummaryResponse toSummary(Village village)
    {
        Objects.requireNonNull(village, "village must not be null");

        return new VillageSummaryResponse(
                village.getId(),
                village.getArabicName(),
                village.getEnglishName(),
                village.getGovernorateId()
        );
    }
}