package ps.qaryati.api.visitor.contribution.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** A dated, unverified publication candidate, separate from visitor claims. */
public record WikidataEvidence(
        String entityId,
        String governorateEntityId,
        Instant retrievedAt,
        BigDecimal latitude,
        BigDecimal longitude,
        BigDecimal elevationMeters,
        BigDecimal landAreaDunams,
        VillageProposal.Population population
) { }
