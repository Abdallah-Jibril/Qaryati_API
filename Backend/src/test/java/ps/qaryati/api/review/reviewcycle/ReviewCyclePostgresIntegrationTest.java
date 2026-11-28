package ps.qaryati.api.review.reviewcycle;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueueSort;
import ps.qaryati.api.review.reviewcycle.application.ReviewCycleException;
import ps.qaryati.api.review.reviewcycle.application.ReviewCycleQueryService;
import ps.qaryati.api.review.reviewcycle.application.ReviewSnapshotService;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.SourceSnapshot;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class ReviewCyclePostgresIntegrationTest extends PostgresIntegrationTest
{
    @Autowired JdbcTemplate jdbc;
    @Autowired ReviewCycleQueryService queries;
    @Autowired ReviewSnapshotService snapshots;
    private final JsonMapper json = JsonMapper.builder().build();
    private UUID reviewer, otherReviewer, village;

    @BeforeEach void seed()
    {
        jdbc.update("delete from review_cycles");
        jdbc.update("delete from village_content_requests");
        reviewer = staff("REVISOR");
        otherReviewer = staff("REVISOR");
        UUID governorate = UUID.randomUUID();
        String code = governorate.toString().substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "محافظة " + code, "Governorate " + code, code);
        village = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,'قرية','Village','PUBLISHED')",
                village, governorate);
    }

    @Test void queueFiltersAssignmentStateSortsAndPaginates()
    {
        UUID oldest = request("PENDING_REVIEW", reviewer, "IN_REVIEW", Instant.parse("2026-01-01T00:00:00Z"), false);
        UUID newest = request("PENDING_REVIEW", reviewer, "IN_REVIEW", Instant.parse("2026-01-03T00:00:00Z"), false);
        request("PENDING_REVIEW", otherReviewer, "IN_REVIEW", Instant.parse("2026-01-04T00:00:00Z"), false);
        request("REJECTED", reviewer, "REJECTED", Instant.parse("2026-01-05T00:00:00Z"), false);
        request("PENDING_REVIEW", reviewer, "WITHDRAWN", Instant.parse("2026-01-06T00:00:00Z"), false);

        var newestPage = queries.queue(reviewer, 0, 1, ReviewQueueSort.NEWEST);
        assertEquals(2, newestPage.totalElements());
        assertEquals(2, newestPage.totalPages());
        assertEquals(newest, newestPage.content().getFirst().requestId());
        assertEquals(oldest, queries.queue(reviewer, 0, 10, ReviewQueueSort.OLDEST)
                .content().getFirst().requestId());
    }

    @Test void assignedDetailUsesFrozenSnapshotAndDetectsTampering()
    {
        UUID request = request("PENDING_REVIEW", reviewer, "IN_REVIEW", Instant.now(), false);
        var before = queries.detail(reviewer, request);
        jdbc.update("insert into content_changes(request_id,operation,target_type,target_record_id,field_name,old_value,new_value,change_reason,conflict_key) "
                        + "values (?,'UPDATE','VILLAGE',?,'englishName','\"Village\"'::jsonb,'\"Changed draft\"'::jsonb,'later','later-change')",
                request, village);
        var after = queries.detail(reviewer, request);
        assertEquals(before.contentSnapshot(), after.contentSnapshot());
        assertEquals("frozen", after.contentSnapshot().changes().getFirst().newValue().asText());
        assertEquals("QRY-REV-001", assertThrows(ReviewCycleException.class,
                () -> queries.detail(otherReviewer, request)).getCode());

        UUID tampered = request("PENDING_REVIEW", reviewer, "IN_REVIEW", Instant.now().plusSeconds(1), true);
        assertEquals("QRY-REV-004", assertThrows(ReviewCycleException.class,
                () -> queries.detail(reviewer, tampered)).getCode());
    }

    @Test void missingAndInactiveDetailsHaveDistinctErrors()
    {
        UUID missingRequest = UUID.randomUUID();
        assertEquals("QRY-REV-002", assertThrows(ReviewCycleException.class,
                () -> queries.detail(reviewer, missingRequest)).getCode());
        UUID inactive = request("REJECTED", reviewer, "REJECTED", Instant.now(), false);
        assertEquals("QRY-REV-003", assertThrows(ReviewCycleException.class,
                () -> queries.detail(reviewer, inactive)).getCode());
    }

    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) values (?,?,?,?,'unused',?)",
                id, id, "Test " + role, id + "@example.test", role);
        return id;
    }

    private ReviewSnapshotService.ReviewSnapshotBundle bundle()
    {
        var change = new ContentChangeSnapshot(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                "UPDATE", "VILLAGE", village, "englishName", json.readTree("\"Village\""),
                json.readTree("\"frozen\""), "reason", "village:name");
        return snapshots.prepare(ContentSnapshot.versionOne(List.of(change)), SourceSnapshot.versionOne(List.of()));
    }

    private UUID request(String requestStatus, UUID assignedReviewer, String cycleStatus,
                         Instant submittedAt, boolean badHash)
    {
        UUID request = UUID.randomUUID();
        jdbc.update("insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,current_review_cycle,title,submitted_at) "
                        + "values (?,?,?,?,'UPDATE_VILLAGE',?,1,'Review request',?)",
                request, village, reviewer, reviewer, requestStatus, submittedAt.atOffset(ZoneOffset.UTC));
        var bundle = bundle();
        String decision = "REJECTED".equals(cycleStatus) ? "REJECTED" : null;
        String reason = "REJECTED".equals(cycleStatus) ? "Correction required" : null;
        Instant decided = "REJECTED".equals(cycleStatus) ? submittedAt.plusSeconds(1) : null;
        Instant withdrawn = "WITHDRAWN".equals(cycleStatus) ? submittedAt.plusSeconds(1) : null;
        jdbc.update("insert into review_cycles(request_id,reviewer_id,cycle_number,status,submitted_at,decision,decision_reason,decided_at,withdrawn_at,content_snapshot,source_snapshot,snapshot_hash) "
                        + "values (?,?,1,?,?,?,?,?,?,?::jsonb,?::jsonb,?)",
                request, assignedReviewer, cycleStatus, submittedAt.atOffset(ZoneOffset.UTC), decision, reason,
                decided == null ? null : decided.atOffset(ZoneOffset.UTC),
                withdrawn == null ? null : withdrawn.atOffset(ZoneOffset.UTC),
                bundle.contentJson(), bundle.sourceJson(), badHash ? "0".repeat(64) : bundle.snapshotHash());
        return request;
    }
}
