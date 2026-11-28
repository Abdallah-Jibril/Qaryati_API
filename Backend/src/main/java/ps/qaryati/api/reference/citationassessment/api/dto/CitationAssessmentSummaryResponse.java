package ps.qaryati.api.reference.citationassessment.api.dto;

import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import java.time.Instant;
import java.util.UUID;

public record CitationAssessmentSummaryResponse(
        UUID citationId,
        UUID requestId,
        UUID villageId,
        UUID contentChangeId,
        SourceSummaryResponse source,
        String pageNumber,
        String sectionName,
        String referenceNote,
        EvidenceStatus evidenceStatus,
        Instant createdAt)
{
}
