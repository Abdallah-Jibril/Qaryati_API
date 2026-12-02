package ps.qaryati.api.editor.reviewfeedback.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.editor.reviewfeedback.api.dto.ReviewFeedbackResponse;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;

/** Reads only requests owned by the authenticated editor and their review cycles. */
@Repository
@RequiredArgsConstructor
public class EditorReviewFeedbackRepository
{
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public Optional<RequestRow> findOwnedRequest(UUID requestId, UUID editorId)
    {
        return jdbc.query("""
                SELECT id, type, status, version, current_review_cycle
                FROM village_content_requests
                WHERE id = ? AND assigned_editor_id = ?
                """, (rs, _) -> new RequestRow(rs.getObject("id", UUID.class), rs.getString("type"),
                rs.getString("status"), rs.getLong("version"), rs.getInt("current_review_cycle")),
                requestId, editorId).stream().findFirst();
    }

    public List<ReviewFeedbackResponse.Cycle> findCycles(UUID requestId)
    {
        return jdbc.query("""
                SELECT rc.id, rc.cycle_number, rc.status, rc.decision, rc.decision_reason,
                       rc.submitted_at, rc.decided_at, rc.withdrawn_at, rc.assessment_history_complete,
                       su.id reviewer_id, su.full_name reviewer_name
                FROM review_cycles rc
                JOIN staff_users su ON su.id = rc.reviewer_id
                WHERE rc.request_id = ?
                ORDER BY rc.cycle_number DESC
                """, (rs, _) -> new ReviewFeedbackResponse.Cycle(
                rs.getObject("id", UUID.class), rs.getInt("cycle_number"), rs.getString("status"),
                rs.getString("decision"), rs.getString("decision_reason"),
                rs.getObject("submitted_at", OffsetDateTime.class).toInstant(),
                instantOrNull(rs.getObject("decided_at", OffsetDateTime.class)),
                instantOrNull(rs.getObject("withdrawn_at", OffsetDateTime.class)),
                new ReviewFeedbackResponse.Reviewer(rs.getObject("reviewer_id", UUID.class),
                        rs.getString("reviewer_name")), rs.getBoolean("assessment_history_complete"), List.of()),
                requestId);
    }

    /** Fetches all saved citation assessments for one request in a single read. */
    public List<AssessmentRow> findAssessments(UUID requestId)
    {
        return jdbc.query("""
                SELECT rc.id review_cycle_id, a.citation_id, a.source_id, a.evidence_status,
                       a.assessment_note, a.assessed_by, a.assessed_at,
                       a.citation_snapshot::text citation_snapshot,
                       a.source_snapshot::text source_snapshot
                FROM review_cycles rc
                JOIN review_cycle_citation_assessments a ON a.review_cycle_id = rc.id
                WHERE rc.request_id = ?
                ORDER BY rc.cycle_number DESC, a.citation_id
                """, (rs, _) -> new AssessmentRow(rs.getObject("review_cycle_id", UUID.class),
                new ReviewFeedbackResponse.CitationAssessment(rs.getObject("citation_id", UUID.class),
                        rs.getObject("source_id", UUID.class), rs.getString("evidence_status"),
                        rs.getString("assessment_note"), rs.getObject("assessed_by", UUID.class),
                        instantOrNull(rs.getObject("assessed_at", OffsetDateTime.class)),
                        json.readTree(rs.getString("citation_snapshot")),
                        json.readTree(rs.getString("source_snapshot")))), requestId);
    }

    private static java.time.Instant instantOrNull(OffsetDateTime value)
    {
        return value == null ? null : value.toInstant();
    }

    public record RequestRow(UUID id, String type, String status, long version, int currentReviewCycle)
    {
        public RequestRow(UUID id, String status, long version, int currentReviewCycle)
        {
            this(id, "UPDATE_VILLAGE", status, version, currentReviewCycle);
        }
    }

    public record AssessmentRow(UUID reviewCycleId, ReviewFeedbackResponse.CitationAssessment assessment) {}
}
