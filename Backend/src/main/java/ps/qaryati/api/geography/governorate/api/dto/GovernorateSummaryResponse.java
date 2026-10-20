package ps.qaryati.api.geography.governorate.api.dto;

import java.util.UUID;

public record GovernorateSummaryResponse(
        UUID id,
        String code,
        String arabicName,
        String englishName
)
{
}