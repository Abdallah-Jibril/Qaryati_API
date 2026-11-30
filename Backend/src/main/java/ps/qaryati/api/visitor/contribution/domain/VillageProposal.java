package ps.qaryati.api.visitor.contribution.domain;

import java.math.BigDecimal;

/** Optional visitor-authored data retained for staff review. */
public record VillageProposal(
        String nameOrigin,
        BigDecimal elevationMeters,
        BigDecimal landAreaDunams,
        String historicalOverview,
        String localAuthorityName,
        AuthorityType localAuthorityType,
        Population population
) {
    public enum AuthorityType { VILLAGE_COUNCIL, MUNICIPALITY, JOINT_COUNCIL, OTHER }

    public record Population(long value, int referenceYear) { }
}
