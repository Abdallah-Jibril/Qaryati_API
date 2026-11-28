package ps.qaryati.api.reference.citationassessment.infrastructure;

import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.reference.source.domain.SourceType;
import java.time.Instant;
import java.util.UUID;

public record CitationAssessmentRow(
        UUID citationId, Instant citationCreatedAt, Instant citationUpdatedAt,
        UUID requestId, UUID villageId, String requestStatus,
        UUID contentChangeId, String operation, String targetType, UUID targetRecordId,
        String fieldName, String oldValue, String newValue,
        UUID sourceId, SourceType sourceType, String sourceTitle, AuthorityType authorityType,
        String author, String publisher, Integer publicationYear, String url, String sourceNotes,
        Instant sourceCreatedAt, Instant sourceUpdatedAt,
        String pageNumber, String sectionName, String referenceNote,
        EvidenceStatus evidenceStatus, UUID assessedBy, String assessmentNote, Instant assessedAt)
{
}
