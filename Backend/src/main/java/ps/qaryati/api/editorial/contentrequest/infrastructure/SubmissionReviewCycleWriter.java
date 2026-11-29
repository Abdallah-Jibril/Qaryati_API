package ps.qaryati.api.editorial.contentrequest.infrastructure;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.review.reviewcycle.application.ReviewSnapshotService.ReviewSnapshotBundle;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class SubmissionReviewCycleWriter
{
    private final JdbcTemplate jdbc;

    public void create(UUID requestId, UUID revisorId, int cycleNumber, Instant submittedAt,
                       ReviewSnapshotBundle snapshot)
    {
        jdbc.update("""
                insert into review_cycles(request_id, reviewer_id, cycle_number, status, submitted_at,
                                          content_snapshot, source_snapshot, snapshot_hash)
                values (?, ?, ?, 'IN_REVIEW', ?, ?::jsonb, ?::jsonb, ?)
                """, requestId, revisorId, cycleNumber, submittedAt.atOffset(ZoneOffset.UTC),
                snapshot.contentJson(), snapshot.sourceJson(), snapshot.snapshotHash());
    }
}
