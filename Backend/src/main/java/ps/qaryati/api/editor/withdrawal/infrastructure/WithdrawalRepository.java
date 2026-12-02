package ps.qaryati.api.editor.withdrawal.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Locks the same request then cycle rows as Revisor decisions. */
@Repository
@RequiredArgsConstructor
public class WithdrawalRepository
{
    private final JdbcTemplate jdbc;

    public Optional<Submission> lockSubmission(UUID id)
    {
        return jdbc.query("""
                SELECT id, village_id, assigned_editor_id, type, status, version, current_review_cycle
                FROM village_content_requests WHERE id = ? FOR UPDATE
                """, (rs, _) -> new Submission(rs.getObject("id", UUID.class),
                rs.getObject("village_id", UUID.class), rs.getObject("assigned_editor_id", UUID.class),
                rs.getString("type"), rs.getString("status"), rs.getLong("version"),
                rs.getInt("current_review_cycle")), id).stream().findFirst();
    }

    public Optional<Cycle> lockCycle(UUID requestId, int number)
    {
        return jdbc.query("""
                SELECT id, status, decision, decided_at FROM review_cycles
                WHERE request_id = ? AND cycle_number = ? FOR UPDATE
                """, (rs, _) -> new Cycle(rs.getObject("id", UUID.class), rs.getString("status"),
                rs.getString("decision"), rs.getTimestamp("decided_at") == null ? null :
                rs.getTimestamp("decided_at").toInstant()), requestId, number).stream().findFirst();
    }

    public int withdrawSubmission(Submission submission)
    {
        return jdbc.update("""
                UPDATE village_content_requests SET status = 'DRAFT', version = version + 1,
                    updated_at = CURRENT_TIMESTAMP WHERE id = ? AND assigned_editor_id = ?
                    AND status = 'PENDING_REVIEW' AND version = ? AND current_review_cycle = ?
                """, submission.id(), submission.editorId(), submission.version(), submission.cycleNumber());
    }

    public int withdrawCycle(UUID cycleId, Instant when)
    {
        return jdbc.update("""
                UPDATE review_cycles SET status = 'WITHDRAWN', withdrawn_at = ?, updated_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'IN_REVIEW' AND decision IS NULL AND decided_at IS NULL
                """, Timestamp.from(when), cycleId);
    }

    public record Submission(UUID id, UUID villageId, UUID editorId, String type,
                             String status, long version, int cycleNumber) {}

    public record Cycle(UUID id, String status, String decision, Instant decidedAt) {}
}
