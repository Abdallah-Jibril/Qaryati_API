package ps.qaryati.api.reference.citationassessment.api.dto;

import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import tools.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.UUID;

public record CitationAssessmentDetailResponse(
        UUID citationId,
        UUID requestId,
        UUID villageId,
        String requestStatus,
        UUID contentChangeId,
        String operation,
        String targetType,
        UUID targetRecordId,
        String fieldName,
        JsonNode oldValue,
        JsonNode newValue,
        SourceDetailResponse source,
        String pageNumber,
        String sectionName,
        String referenceNote,
        EvidenceStatus evidenceStatus,
        UUID assessedBy,
        String assessmentNote,
        Instant assessedAt,
        Instant createdAt,
        Instant updatedAt)
{
}
