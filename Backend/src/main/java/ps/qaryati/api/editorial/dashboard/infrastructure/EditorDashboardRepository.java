package ps.qaryati.api.editorial.dashboard.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/** Aggregates portfolio counters directly from requests assigned to the editor. */
@Repository
@RequiredArgsConstructor
public class EditorDashboardRepository
{
    private final JdbcTemplate jdbc;

    /** Counts the editor's drafts, review states, and open new-village assignments in one query. */
    public Counts counts(UUID editorId)
    {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FILTER (WHERE type = 'UPDATE_VILLAGE' AND status = 'DRAFT') update_drafts,
                       COUNT(*) FILTER (WHERE type = 'NEW_VILLAGE' AND status = 'DRAFT'
                           AND EXISTS (SELECT 1 FROM villages v WHERE v.id = village_id AND v.status = 'DRAFT')) new_village_assignments,
                       COUNT(*) FILTER (WHERE status = 'PENDING_REVIEW') pending_review,
                       COUNT(*) FILTER (WHERE status = 'REJECTED') rejected,
                       COUNT(*) FILTER (WHERE status = 'APPROVED') approved
                FROM village_content_requests
                WHERE assigned_editor_id = ?
                """, (rs, _) -> new Counts(rs.getLong("update_drafts"),
                rs.getLong("new_village_assignments"), rs.getLong("pending_review"),
                rs.getLong("rejected"), rs.getLong("approved")), editorId);
    }

    /** Holds the dashboard counts for one editor. */
    public record Counts(long updateDrafts, long newVillageAssignments,
                         long pendingReview, long rejected, long approved) {}
}
