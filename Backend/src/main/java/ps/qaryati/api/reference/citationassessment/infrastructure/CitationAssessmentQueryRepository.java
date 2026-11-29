package ps.qaryati.api.reference.citationassessment.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.reference.source.domain.SourceType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/** Reads citations together with their owning review assignments. */
@Repository
@RequiredArgsConstructor
public class CitationAssessmentQueryRepository
{
    private static final String FIND_ASSIGNED = """
            SELECT sc.id citation_id, sc.created_at citation_created_at, sc.updated_at citation_updated_at,
                   r.id request_id, r.village_id, r.status request_status,
                   cc.id content_change_id, cc.operation, cc.target_type, cc.target_record_id,
                   cc.field_name, cc.old_value::text old_value, cc.new_value::text new_value,
                   s.id source_id, s.type source_type, s.title source_title, s.authority_type,
                   s.author, s.publisher, s.publication_year, s.url, s.notes source_notes,
                   s.created_at source_created_at, s.updated_at source_updated_at,
                   sc.page_number, sc.section_name, sc.reference_note, sc.evidence_status,
                   sc.assessed_by, sc.assessment_note, sc.assessed_at
            FROM source_citations sc
            JOIN sources s ON s.id = sc.source_id
            JOIN content_changes cc ON cc.id = sc.content_change_id
            JOIN village_content_requests r ON r.id = cc.request_id
            JOIN review_cycles rc ON rc.request_id = r.id
                 AND rc.cycle_number = r.current_review_cycle AND rc.status = 'IN_REVIEW'
            WHERE rc.reviewer_id = ? AND r.status = 'PENDING_REVIEW' AND sc.evidence_status = ?
            ORDER BY sc.created_at ASC, sc.id ASC
            LIMIT ? OFFSET ?
            """;

    private static final String COUNT_ASSIGNED = """
            SELECT COUNT(*)
            FROM source_citations sc
            JOIN content_changes cc ON cc.id = sc.content_change_id
            JOIN village_content_requests r ON r.id = cc.request_id
            JOIN review_cycles rc ON rc.request_id = r.id
                 AND rc.cycle_number = r.current_review_cycle AND rc.status = 'IN_REVIEW'
            WHERE rc.reviewer_id = ? AND r.status = 'PENDING_REVIEW' AND sc.evidence_status = ?
            """;

    private static final String FIND_ASSIGNED_BY_ID = """
            SELECT sc.id citation_id, sc.created_at citation_created_at, sc.updated_at citation_updated_at,
                   r.id request_id, r.village_id, r.status request_status,
                   cc.id content_change_id, cc.operation, cc.target_type, cc.target_record_id,
                   cc.field_name, cc.old_value::text old_value, cc.new_value::text new_value,
                   s.id source_id, s.type source_type, s.title source_title, s.authority_type,
                   s.author, s.publisher, s.publication_year, s.url, s.notes source_notes,
                   s.created_at source_created_at, s.updated_at source_updated_at,
                   sc.page_number, sc.section_name, sc.reference_note, sc.evidence_status,
                   sc.assessed_by, sc.assessment_note, sc.assessed_at
            FROM source_citations sc
            JOIN sources s ON s.id = sc.source_id
            JOIN content_changes cc ON cc.id = sc.content_change_id
            JOIN village_content_requests r ON r.id = cc.request_id
            JOIN review_cycles rc ON rc.request_id = r.id
                 AND rc.cycle_number = r.current_review_cycle AND rc.status = 'IN_REVIEW'
            WHERE rc.reviewer_id = ? AND r.status = 'PENDING_REVIEW' AND sc.id = ?
            """;

    private final JdbcTemplate jdbc;

    /**
     * Finds assigned for the citation assessment operation.
     *
     * @param revisorId the authenticated revisor ID
     * @param status the status used for validation or filtering
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @return the requested page and its pagination totals
     */
    public Page<CitationAssessmentRow> findAssigned(
            UUID revisorId, EvidenceStatus status, int page, int size)
    {
        Long total = jdbc.queryForObject(
                COUNT_ASSIGNED, Long.class,
                revisorId, status.name());
        List<CitationAssessmentRow> rows = jdbc.query(
                FIND_ASSIGNED,
                this::mapRow, revisorId, status.name(), size, page * size);
        return new PageImpl<>(rows, PageRequest.of(page, size), total == null ? 0 : total);
    }

    /**
     * Finds citation assessment records matching ID.
     *
     * @param revisorId the authenticated revisor ID
     * @param citationId the source citation ID
     * @return the matching citation assessment row if present
     */
    public Optional<CitationAssessmentRow> findAssignedById(UUID revisorId, UUID citationId)
    {
        return jdbc.query(
                FIND_ASSIGNED_BY_ID,
                this::mapRow, revisorId, citationId).stream().findFirst();
    }

    /**
     * Finds context for the citation assessment operation.
     *
     * @param citationId the source citation ID
     * @return the matching citation assessment context if present
     */
    public Optional<CitationAssessmentContext> findContext(UUID citationId)
    {
        String sql = """
                SELECT r.id request_id, r.village_id, r.status request_status, rc.reviewer_id
                FROM source_citations sc
                JOIN content_changes cc ON cc.id = sc.content_change_id
                JOIN village_content_requests r ON r.id = cc.request_id
                LEFT JOIN review_cycles rc ON rc.request_id = r.id
                     AND rc.cycle_number = r.current_review_cycle AND rc.status = 'IN_REVIEW'
                WHERE sc.id = ?
                """;
        return jdbc.query(sql, (rs, _) -> new CitationAssessmentContext(
                uuid(rs, "request_id"), uuid(rs, "village_id"), rs.getString("request_status"),
                uuid(rs, "reviewer_id")), citationId).stream().findFirst();
    }

    /**
     * Maps the citation assignment and joined source fields from the database result.
     *
     * @param rs the rs supplied to this operation
     * @param rowNumber the row number supplied to this operation
     * @return the resulting citation assessment row
     * @throws SQLException if the operation cannot be completed
     */
    private CitationAssessmentRow mapRow(ResultSet rs, int rowNumber) throws SQLException
    {
        return new CitationAssessmentRow(
                uuid(rs, "citation_id"), instant(rs, "citation_created_at"), instant(rs, "citation_updated_at"),
                uuid(rs, "request_id"), uuid(rs, "village_id"), rs.getString("request_status"),
                uuid(rs, "content_change_id"), rs.getString("operation"), rs.getString("target_type"),
                uuid(rs, "target_record_id"), rs.getString("field_name"), rs.getString("old_value"),
                rs.getString("new_value"), uuid(rs, "source_id"), SourceType.valueOf(rs.getString("source_type")),
                rs.getString("source_title"), AuthorityType.valueOf(rs.getString("authority_type")),
                rs.getString("author"), rs.getString("publisher"), rs.getObject("publication_year", Integer.class),
                rs.getString("url"), rs.getString("source_notes"), instant(rs, "source_created_at"),
                instant(rs, "source_updated_at"), rs.getString("page_number"), rs.getString("section_name"),
                rs.getString("reference_note"), EvidenceStatus.valueOf(rs.getString("evidence_status")),
                uuid(rs, "assessed_by"), rs.getString("assessment_note"), instant(rs, "assessed_at"));
    }

    /**
     * Reads a UUID from the named result-set column.
     *
     * @param rs the rs supplied to this operation
     * @param column the column supplied to this operation
     * @return the identifier of the selected or created record
     * @throws SQLException if the operation cannot be completed
     */
    private static UUID uuid(ResultSet rs, String column) throws SQLException
    {
        return rs.getObject(column, UUID.class);
    }

    /**
     * Reads a nullable timestamp as an instant.
     *
     * @param rs the rs supplied to this operation
     * @param column the column supplied to this operation
     * @return the resulting instant
     * @throws SQLException if the operation cannot be completed
     */
    private static Instant instant(ResultSet rs, String column) throws SQLException
    {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
