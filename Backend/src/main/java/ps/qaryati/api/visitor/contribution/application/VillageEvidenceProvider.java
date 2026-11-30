package ps.qaryati.api.visitor.contribution.application;

import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;

import java.math.BigDecimal;
import java.util.Optional;

public interface VillageEvidenceProvider {
    Optional<WikidataEvidence> lookup(Identity identity);

    record Identity(String entityId, String arabicName, String englishName, String governorateArabicName,
                    String governorateEnglishName, BigDecimal latitude, BigDecimal longitude) { }
}
