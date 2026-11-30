package ps.qaryati.api.revisor.dashboard.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/** Reads all Revisor dashboard counters in one database round trip. */
@Repository
@RequiredArgsConstructor
public class RevisorDashboardRepository
{
    static final String COUNTS_SQL = """
            SELECT
                (SELECT COUNT(*)
                 FROM review_cycles rc
                 JOIN village_content_requests r ON r.id = rc.request_id
                 WHERE rc.reviewer_id = ?
                   AND r.status = 'PENDING_REVIEW'
                   AND rc.cycle_number = r.current_review_cycle
                   AND rc.status = 'IN_REVIEW') AS assigned_review_requests,
                (SELECT COUNT(*)
                 FROM source_citations sc
                 JOIN content_changes cc ON cc.id = sc.content_change_id
                 JOIN village_content_requests r ON r.id = cc.request_id
                 JOIN review_cycles rc ON rc.request_id = r.id
                      AND rc.cycle_number = r.current_review_cycle
                      AND rc.status = 'IN_REVIEW'
                 WHERE rc.reviewer_id = ?
                   AND r.status = 'PENDING_REVIEW'
                   AND sc.evidence_status = 'PENDING') AS pending_citation_assessments,
                (SELECT COUNT(DISTINCT conflicts.id)
                 FROM conflict_cases conflicts
                 JOIN conflict_case_changes links ON links.conflict_case_id = conflicts.id
                 JOIN content_changes cc ON cc.id = links.content_change_id
                 JOIN village_content_requests r ON r.id = cc.request_id
                 JOIN review_cycles rc ON rc.request_id = r.id
                      AND rc.cycle_number = r.current_review_cycle
                      AND rc.status = 'IN_REVIEW'
                 WHERE rc.reviewer_id = ?
                   AND r.status = 'PENDING_REVIEW'
                   AND conflicts.status IN ('POTENTIAL', 'CONFIRMED')) AS unresolved_conflicts,
                (SELECT COUNT(*)
                 FROM visitor_suggestions suggestions
                 WHERE suggestions.type = 'CORRECTION'
                   AND suggestions.status = 'SUBMITTED') AS pending_visitor_corrections
            """;

    private final JdbcTemplate jdbc;

    /**
     * Returns dashboard counts scoped to active assignments where assignment applies.
     *
     * @param revisorId authenticated Revisor identifier
     * @return all dashboard counters
     */
    public Counts counts(UUID revisorId)
    {
        return jdbc.queryForObject(COUNTS_SQL, (result, _) -> new Counts(
                result.getLong("assigned_review_requests"),
                result.getLong("pending_citation_assessments"),
                result.getLong("unresolved_conflicts"),
                result.getLong("pending_visitor_corrections")),
                revisorId, revisorId, revisorId);
    }

    /** Revisor workload counters returned by the aggregate query. */
    public record Counts(long assignedReviewRequests, long pendingCitationAssessments,
                         long unresolvedConflicts, long pendingVisitorCorrections)
    {
    }
}
