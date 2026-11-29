package ps.qaryati.api.reference.citationassessment.infrastructure;

import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.reference.source.domain.SourceType;
import java.time.Instant;
import java.util.UUID;

/**
 * Read projection that joins the assigned citation, source, and proposed change.
 *
 * @param citationId the source citation ID
 * @param citationCreatedAt the citation created at supplied to this operation
 * @param citationUpdatedAt the citation updated at supplied to this operation
 * @param requestId the content request ID
 * @param villageId the village ID
 * @param requestStatus the request status supplied to this operation
 * @param contentChangeId the content change ID ID
 * @param operation the operation supplied to this operation
 * @param targetType the target type supplied to this operation
 * @param targetRecordId the target record ID ID
 * @param fieldName the field name supplied to this operation
 * @param oldValue the old value supplied to this operation
 * @param newValue the new value supplied to this operation
 * @param sourceId the catalog source ID
 * @param sourceType the source type supplied to this operation
 * @param sourceTitle the source title supplied to this operation
 * @param authorityType the authority type supplied to this operation
 * @param author the author supplied to this operation
 * @param publisher the publisher supplied to this operation
 * @param publicationYear the publication year supplied to this operation
 * @param url the URL supplied to this operation
 * @param sourceNotes the source notes supplied to this operation
 * @param sourceCreatedAt the source created at supplied to this operation
 * @param sourceUpdatedAt the source updated at supplied to this operation
 * @param pageNumber the page number supplied to this operation
 * @param sectionName the section name supplied to this operation
 * @param referenceNote the reference note supplied to this operation
 * @param evidenceStatus the state of the citation evidence
 * @param assessedBy the assessed by ID
 * @param assessmentNote the assessment note supplied to this operation
 * @param assessedAt the assessed at supplied to this operation
 */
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
