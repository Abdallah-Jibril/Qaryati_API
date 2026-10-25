package ps.qaryati.api.geography.village.api.dto;

import java.util.UUID;

public record VillageSummaryResponse(
        UUID id,
        String arabicName,
        String englishName,
        UUID governorateId
) {
}