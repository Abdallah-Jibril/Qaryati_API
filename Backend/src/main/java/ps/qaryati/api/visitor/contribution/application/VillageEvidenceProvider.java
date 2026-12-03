package ps.qaryati.api.visitor.contribution.application;

import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;

import java.math.BigDecimal;
import java.util.Optional;

/** Defines how a contribution can obtain optional evidence for a specific village identity. */
public interface VillageEvidenceProvider {
    /** Returns evidence only when the provider can substantiate the requested village. */
    Optional<WikidataEvidence> lookup(Identity identity);

    /** Carries the submitted names, official governorate names, and optional coordinates for matching. */
    record Identity(String entityId, String arabicName, String englishName, String governorateArabicName,
                    String governorateEnglishName, BigDecimal latitude, BigDecimal longitude) { }
}
