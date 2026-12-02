package ps.qaryati.api.editor.villagedraft.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService.ReviewSnapshotBundle;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

/** Persists a review cycle with its frozen content, sources, and snapshot hash. */
@Repository
@RequiredArgsConstructor
public class SubmissionReviewCycleWriter
{
    private final JdbcTemplate jdbc;

    /** Inserts the new cycle for the selected reviewer inside the draft submission transaction. */
    public void create(UUID requestId, UUID revisorId, int cycleNumber, Instant submittedAt,
                       ReviewSnapshotBundle snapshot)
    {
        jdbc.update("""
                insert into review_cycles(request_id, reviewer_id, cycle_number, status, submitted_at,
                                          content_snapshot, source_snapshot, snapshot_hash,
                                          assessment_history_complete)
                values (?, ?, ?, 'IN_REVIEW', ?, ?::jsonb, ?::jsonb, ?, TRUE)
                """, requestId, revisorId, cycleNumber, submittedAt.atOffset(ZoneOffset.UTC),
                snapshot.contentJson(), snapshot.sourceJson(), snapshot.snapshotHash());
    }
}
