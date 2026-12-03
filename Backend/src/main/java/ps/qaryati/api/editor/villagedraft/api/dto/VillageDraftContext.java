package ps.qaryati.api.editor.villagedraft.api.dto;

import ps.qaryati.api.visitor.geography.village.domain.Village;

import java.math.BigDecimal;
import java.util.UUID;

/** Identifies an editor-owned draft's village and the location recorded for it. */
public record VillageDraftContext(String arabicName, String englishName, UUID governorateId,
                                  String locationDescription, BigDecimal latitude, BigDecimal longitude)
{
    /** Selects the staff-facing fields from the village associated with an authorized draft. */
    public static VillageDraftContext from(Village village)
    {
        return new VillageDraftContext(village.getArabicName(), village.getEnglishName(),
                village.getGovernorateId(), village.getLocationDescription(), village.getLatitude(), village.getLongitude());
    }
}
