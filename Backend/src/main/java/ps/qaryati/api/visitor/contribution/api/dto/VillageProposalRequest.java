package ps.qaryati.api.visitor.contribution.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.visitor.contribution.domain.VillageProposal;

import java.math.BigDecimal;

/** Validates optional source-backed attributes supplied by a visitor proposing a village. */
public record VillageProposalRequest(
        @Size(max = 1000) String nameOrigin,
        @DecimalMin("-500") @DecimalMax("10000") @Digits(integer = 6, fraction = 2) BigDecimal elevationMeters,
        @DecimalMin(value = "0", inclusive = false) @Digits(integer = 12, fraction = 2) BigDecimal landAreaDunams,
        @Size(max = 4000) String historicalOverview,
        @Size(max = 50) String localAuthorityName,
        VillageProposal.AuthorityType localAuthorityType,
        @Valid Population population
) {
    /** Represents a positive population observation and its reference year. */
    public record Population(@NotNull @Positive Long value, @NotNull @Min(1000) @Max(2200) Integer referenceYear) { }

    /** Converts optional visitor attributes to the separate proposal stored with the suggestion. */
    public VillageProposal toProposal() {
        VillageProposal.Population observation = population == null ? null
                : new VillageProposal.Population(population.value(), population.referenceYear());
        return new VillageProposal(nameOrigin, elevationMeters, landAreaDunams, historicalOverview,
                localAuthorityName, localAuthorityType, observation);
    }
}
