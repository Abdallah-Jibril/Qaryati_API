package ps.qaryati.api.review.reviewcycle.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueueItemResponse;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueueSort;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ReviewCycleQueryRepository
{
    private static final String COUNT_ASSIGNED_QUEUE = """
            SELECT COUNT(*)
            FROM review_cycles rc
            JOIN village_content_requests r ON r.id = rc.request_id
            JOIN villages v ON v.id = r.village_id
            WHERE rc.reviewer_id = ?
              AND r.status = 'PENDING_REVIEW'
              AND rc.cycle_number = r.current_review_cycle
              AND rc.status = 'IN_REVIEW'
            """;

    private static final String FIND_ASSIGNED_QUEUE_NEWEST = """
            SELECT r.id request_id, rc.id cycle_id, rc.cycle_number, r.village_id,
                   v.arabic_name, v.english_name, r.type, r.title, rc.submitted_at
            FROM review_cycles rc
            JOIN village_content_requests r ON r.id = rc.request_id
            JOIN villages v ON v.id = r.village_id
            WHERE rc.reviewer_id = ?
              AND r.status = 'PENDING_REVIEW'
              AND rc.cycle_number = r.current_review_cycle
              AND rc.status = 'IN_REVIEW'
            ORDER BY rc.submitted_at DESC, rc.id DESC
            LIMIT ? OFFSET ?
            """;

    private static final String FIND_ASSIGNED_QUEUE_OLDEST = """
            SELECT r.id request_id, rc.id cycle_id, rc.cycle_number, r.village_id,
                   v.arabic_name, v.english_name, r.type, r.title, rc.submitted_at
            FROM review_cycles rc
            JOIN village_content_requests r ON r.id = rc.request_id
            JOIN villages v ON v.id = r.village_id
            WHERE rc.reviewer_id = ?
              AND r.status = 'PENDING_REVIEW'
              AND rc.cycle_number = r.current_review_cycle
              AND rc.status = 'IN_REVIEW'
            ORDER BY rc.submitted_at ASC, rc.id ASC
            LIMIT ? OFFSET ?
            """;

    private static final RowMapper<ReviewQueueItemResponse> QUEUE_ITEM_MAPPER = (rs, _) ->
            new ReviewQueueItemResponse(
                    rs.getObject("request_id", UUID.class), rs.getObject("cycle_id", UUID.class),
                    rs.getInt("cycle_number"), rs.getObject("village_id", UUID.class),
                    rs.getString("arabic_name"), rs.getString("english_name"), rs.getString("type"),
                    rs.getString("title"), rs.getObject("submitted_at", OffsetDateTime.class).toInstant());

    private final JdbcTemplate jdbc;

    public ReviewCycleQueryRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public QueueResult findAssignedQueue(UUID reviewerId, int page, int size, ReviewQueueSort sort)
    {
        Long total = jdbc.queryForObject(COUNT_ASSIGNED_QUEUE, Long.class, reviewerId);
        List<ReviewQueueItemResponse> content;
        if (sort == ReviewQueueSort.OLDEST)
            content = jdbc.query(FIND_ASSIGNED_QUEUE_OLDEST, QUEUE_ITEM_MAPPER,
                    reviewerId, size, (long) page * size);
        else
            content = jdbc.query(FIND_ASSIGNED_QUEUE_NEWEST, QUEUE_ITEM_MAPPER,
                    reviewerId, size, (long) page * size);
        return new QueueResult(content, total == null ? 0 : total);
    }

    public Optional<DetailRow> findCurrent(UUID requestId)
    {
        String sql = "SELECT r.id request_id,rc.id cycle_id,rc.reviewer_id,rc.cycle_number,r.status request_status,"
                + "rc.status cycle_status,r.type,r.title,r.village_id,v.arabic_name,v.english_name,rc.submitted_at,"
                + "rc.content_snapshot::text content_snapshot,rc.source_snapshot::text source_snapshot,rc.snapshot_hash "
                + "FROM village_content_requests r JOIN review_cycles rc ON rc.request_id=r.id "
                + "AND rc.cycle_number=r.current_review_cycle JOIN villages v ON v.id=r.village_id WHERE r.id=?";
        return jdbc.query(sql, (rs, row) -> new DetailRow(
                rs.getObject("request_id", UUID.class), rs.getObject("cycle_id", UUID.class),
                rs.getObject("reviewer_id", UUID.class), rs.getInt("cycle_number"),
                rs.getString("request_status"), rs.getString("cycle_status"), rs.getString("type"),
                rs.getString("title"), rs.getObject("village_id", UUID.class), rs.getString("arabic_name"),
                rs.getString("english_name"), rs.getObject("submitted_at", OffsetDateTime.class).toInstant(),
                rs.getString("content_snapshot"), rs.getString("source_snapshot"), rs.getString("snapshot_hash")), requestId)
                .stream().findFirst();
    }

    public boolean requestExists(UUID requestId)
    {
        Boolean exists = jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM village_content_requests WHERE id=?)",
                Boolean.class, requestId);
        return Boolean.TRUE.equals(exists);
    }

    public record QueueResult(List<ReviewQueueItemResponse> content, long total) {}
    public record DetailRow(UUID requestId, UUID cycleId, UUID reviewerId, int cycleNumber,
                            String requestStatus, String cycleStatus, String requestType, String title,
                            UUID villageId, String villageArabicName, String villageEnglishName,
                            Instant submittedAt, String contentJson, String sourceJson, String snapshotHash) {}
}
