package ps.qaryati.api.editor.villagedraft.api.dto;

import ps.qaryati.api.visitor.contribution.domain.SuggestionSourceType;
import ps.qaryati.api.visitor.contribution.domain.VillageProposal;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Original visitor proposal and separate, unverified provider evidence. */
public record VillageSuggestionEvidenceResponse(
        UUID suggestionId, String arabicName, String englishName,
        SuggestionSourceType sourceType, String sourceValue, String sourceTitle,
        String locationDescription, BigDecimal latitude, BigDecimal longitude,
        String explanation, Instant submittedAt, Instant reviewedAt,
        VillageProposal visitorDetails, WikidataEvidence wikidataEvidence) { }
