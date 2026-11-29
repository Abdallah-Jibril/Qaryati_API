package ps.qaryati.api.visitor.geography.governorate.application;

import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;

import java.util.Objects;

/** Maps governorate records into the response model. */
public final class GovernorateMapper
{
    /** Initializes a governorate mapper. */
    private GovernorateMapper()
    {
    }

    /**
     * Maps the supplied governorate data to summary form.
     *
     * @param governorate the governorate supplied to this operation
     * @return the resulting governorate summary response
     */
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