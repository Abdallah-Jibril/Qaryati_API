package ps.qaryati.api.reference.source.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.reference.source.domain.SourceCitation;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.UUID;

/** Durable, cycle-scoped assessment records and guarded current-state resets. */
@Repository
@RequiredArgsConstructor
public class CitationAssessmentHistoryRepository
{
    private final JdbcTemplate jdbc;

    public boolean canReplaceCurrentAssessments(UUID requestId, int cycleNumber)
    {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT NOT EXISTS (
                    SELECT 1 FROM source_citations sc
                    JOIN content_changes cc ON cc.id = sc.content_change_id
                    WHERE cc.request_id = r.id AND sc.evidence_status <> 'PENDING'
                      AND NOT EXISTS (
                          SELECT 1 FROM review_cycle_citation_assessments h
                          WHERE h.review_cycle_id = rc.id AND h.citation_id = sc.id
                      )
                )
                FROM village_content_requests r
                JOIN review_cycles rc ON rc.request_id = r.id AND rc.cycle_number = ?
                WHERE r.id = ?
                """, Boolean.class, cycleNumber, requestId));
    }

    public int resetCurrentAssessments(UUID requestId)
    {
        return jdbc.update("""
                UPDATE source_citations sc
                SET evidence_status = 'PENDING', assessment_note = NULL,
                    assessed_by = NULL, assessed_at = NULL, updated_at = CURRENT_TIMESTAMP
                FROM content_changes cc
                WHERE cc.id = sc.content_change_id AND cc.request_id = ?
                  AND sc.evidence_status <> 'PENDING'
                """, requestId);
    }

    public int recordAssessment(UUID reviewCycleId, SourceCitation citation, UUID assessorId, Instant assessedAt)
    {
        return jdbc.update("""
                INSERT INTO review_cycle_citation_assessments
                    (review_cycle_id, citation_id, content_change_id, source_id,
                     citation_snapshot, source_snapshot, evidence_status,
                     assessment_note, assessed_by, assessed_at)
                SELECT rc.id, ?, ?, ?,
                    jsonb_build_object(
                        'citationId', item.value->'citationId',
                        'contentChangeId', item.value->'contentChangeId',
                        'pageNumber', item.value->'pageNumber',
                        'sectionName', item.value->'sectionName',
                        'referenceNote', item.value->'referenceNote'),
                    jsonb_build_object(
                        'sourceId', item.value->'sourceId',
                        'sourceType', item.value->'sourceType',
                        'title', item.value->'title',
                        'authorityType', item.value->'authorityType',
                        'author', item.value->'author',
                        'publisher', item.value->'publisher',
                        'publicationYear', item.value->'publicationYear',
                        'url', item.value->'url',
                        'sourceNotes', item.value->'sourceNotes'),
                    ?, ?, ?, ?
                FROM review_cycles rc
                CROSS JOIN LATERAL jsonb_array_elements(rc.source_snapshot->'citations') item
                WHERE rc.id = ? AND item.value->>'citationId' = ?
                  AND item.value->>'contentChangeId' = ?
                  AND item.value->>'sourceId' = ?
                """, citation.getId(), citation.getContentChangeId(), citation.getSourceId(),
                citation.getEvidenceStatus().name(), citation.getAssessmentNote(), assessorId, Timestamp.from(assessedAt),
                reviewCycleId, citation.getId().toString(), citation.getContentChangeId().toString(),
                citation.getSourceId().toString());
    }
}
