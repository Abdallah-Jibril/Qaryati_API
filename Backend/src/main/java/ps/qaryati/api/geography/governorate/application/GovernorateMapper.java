package ps.qaryati.api.geography.governorate.application;

import ps.qaryati.api.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.geography.governorate.domain.Governorate;

import java.util.Objects;

public final class GovernorateMapper
{
    private GovernorateMapper()
    {
    }

    public static GovernorateSummaryResponse toSummary(Governorate governorate)
    {
        Objects.requireNonNull(governorate, "governorate must not be null");

        return new GovernorateSummaryResponse(
                governorate.getId(),
                governorate.getCode(),
                governorate.getArabicName(),
                governorate.getEnglishName()
        );
    }
}