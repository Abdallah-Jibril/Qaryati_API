package ps.qaryati.api.revisor.reviewrequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ApproveReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleException;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewApprovalService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceSnapshot;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class ReviewCyclePostgresIntegrationTest extends PostgresIntegrationTest
{
    @Autowired JdbcTemplate jdbc;
    @Autowired ReviewCycleQueryService queries;
    @Autowired ReviewSnapshotService snapshots;
    @Autowired ReviewApprovalService approvals;
    @Autowired WebApplicationContext web;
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

    @Test void appliesSnapshotUpdatesAndAddsExactlyOnce() throws Exception
    {
        UUID record = UUID.randomUUID();
        var update = nameChange("Village", "Approved village");
        var add = new ContentChangeSnapshot(UUID.randomUUID(), "ADD", "HISTORICAL_EVENT", record,
                null, null, json.readTree("""
                        {"title":"Founded", "description":"Source-backed date", "startYear":1850, "datePrecision":"EXACT_YEAR"}
                        """), "Reviewed evidence", record.toString());
        var review = seedApproval("UPDATE_VILLAGE", List.of(update, add));

        var mvc = MockMvcBuilders.webAppContextSetup(web).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
        mvc.perform(put("/api/v1/revisor/review-requests/{requestId}/approve", review.requestId())
                        .with(jwt().jwt(token -> token.subject(reviewer.toString()))
                                .authorities(new SimpleGrantedAuthority("ROLE_REVISOR")))
                        .header(CorrelationIdFilter.HEADER_NAME, "approve-test")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(review.input())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appliedChanges").value(2))
                .andExpect(jsonPath("$.reviewCycleId").value(review.cycleId().toString()))
                .andExpect(jsonPath("$._links.village.href").value("/api/v1/geography/villages/" + village));
        assertEquals("Approved village", jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
        assertEquals("Founded", jdbc.queryForObject("select title from historical_events where id=?", String.class, record));
        assertEquals("APPROVED", jdbc.queryForObject("select decision from review_cycles where id=?", String.class, review.cycleId()));
        assertEquals(2, jdbc.queryForObject("select count(*) from content_changes where request_id=? and applied_at is not null",
                Integer.class, review.requestId()));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='REVIEW_APPROVED' and correlation_id='approve-test'",
                Integer.class, review.requestId()));
        assertEquals("QRY-REV-003", assertThrows(ReviewCycleException.class,
                () -> approvals.approve(reviewer, review.requestId(), review.input(), "duplicate")).getCode());
    }

    @Test void publishesNewVillageAndRejectsUnassignedOrStaleDecisions()
    {
        jdbc.update("update villages set status='DRAFT' where id=?", village);
        var review = seedApproval("NEW_VILLAGE", List.of(nameChange("Village", "Newly published")));

        assertEquals("QRY-REV-001", assertThrows(ReviewCycleException.class,
                () -> approvals.approve(otherReviewer, review.requestId(), review.input(), "unassigned")).getCode());
        var stale = new ApproveReviewRequest(UUID.randomUUID(), null);
        assertEquals("QRY-REV-003", assertThrows(ReviewCycleException.class,
                () -> approvals.approve(reviewer, review.requestId(), stale, "stale")).getCode());
        approvals.approve(reviewer, review.requestId(), review.input(), "publish");
        assertEquals("PUBLISHED", jdbc.queryForObject("select status from villages where id=?", String.class, village));
        assertEquals("Newly published", jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
    }

    @Test void blocksAnUnresolvedConflictAndDetectsChangedPublishedContent()
    {
        var change = nameChange("Village", "Edited village");
        var review = seedApproval("UPDATE_VILLAGE", List.of(change));
        UUID conflict = UUID.randomUUID();
        jdbc.update("insert into conflict_cases(id,village_id,conflict_key) values (?,?,?)",
                conflict, village, change.conflictKey());
        jdbc.update("insert into conflict_case_changes values (?,?)", conflict, change.changeId());
        assertEquals("QRY-REV-006", assertThrows(ReviewCycleException.class,
                () -> approvals.approve(reviewer, review.requestId(), review.input(), "conflict")).getCode());
        jdbc.update("delete from conflict_cases where id=?", conflict);
        jdbc.update("update villages set english_name='Already changed' where id=?", village);
        assertEquals("QRY-REV-005", assertThrows(ReviewCycleException.class,
                () -> approvals.approve(reviewer, review.requestId(), review.input(), "changed")).getCode());
        assertEquals("PENDING_REVIEW", jdbc.queryForObject("select status from village_content_requests where id=?",
                String.class, review.requestId()));
    }

    @Test void rollsBackAnEarlierUpdateWhenALaterChangeCannotBeApplied()
    {
        var update = nameChange("Village", "Name should roll back");
        UUID invalidChild = UUID.randomUUID();
        var add = new ContentChangeSnapshot(UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff"),
                "ADD", "HISTORICAL_EVENT", invalidChild, null, null,
                json.readTree("{\"title\":\"Incomplete event\"}"), "Incomplete", invalidChild.toString());
        var review = seedApproval("UPDATE_VILLAGE", List.of(update, add));

        assertEquals("QRY-REV-005", assertThrows(ReviewCycleException.class,
                () -> approvals.approve(reviewer, review.requestId(), review.input(), "rollback")).getCode());
        assertEquals("Village", jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
        assertEquals("IN_REVIEW", jdbc.queryForObject("select status from review_cycles where id=?", String.class, review.cycleId()));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='REVIEW_APPROVED'",
                Integer.class, review.requestId()));
    }

    private ContentChangeSnapshot nameChange(String previous, String proposed)
    {
        return new ContentChangeSnapshot(UUID.randomUUID(), "UPDATE", "VILLAGE", village, "englishName",
                json.getNodeFactory().stringNode(previous), json.getNodeFactory().stringNode(proposed),
                "Verified name", village + ":name");
    }

    private record ApprovalFixture(UUID requestId, UUID cycleId)
    {
        private ApproveReviewRequest input() { return new ApproveReviewRequest(cycleId, "Verified"); }
    }

    private ApprovalFixture seedApproval(String type, List<ContentChangeSnapshot> changes)
    {
        UUID id = UUID.randomUUID();
        UUID cycle = UUID.randomUUID();
        var now = Instant.now().atOffset(ZoneOffset.UTC);
        jdbc.update("""
                insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,current_review_cycle,title,submitted_at)
                values (?,?,?,?,?,'PENDING_REVIEW',1,'Review request',?)
                """, id, village, reviewer, reviewer, type, now);
        for (var change : changes)
            jdbc.update("""
                    insert into content_changes(id,request_id,operation,target_type,target_record_id,field_name,old_value,new_value,change_reason,conflict_key)
                    values (?,?,?,?,?,?,?::jsonb,?::jsonb,?,?)
                    """, change.changeId(), id, change.operation(), change.targetType(), change.targetRecordId(),
                    change.fieldName(), change.oldValue() == null ? null : change.oldValue().toString(),
                    change.newValue().toString(), change.changeReason(), change.conflictKey());
        var bundle = snapshots.prepare(ContentSnapshot.versionOne(changes), SourceSnapshot.versionOne(List.of()));
        jdbc.update("""
                insert into review_cycles(id,request_id,reviewer_id,cycle_number,submitted_at,content_snapshot,source_snapshot,snapshot_hash)
                values (?,?,?,1,?,?::jsonb,?::jsonb,?)
                """, cycle, id, reviewer, now, bundle.contentJson(), bundle.sourceJson(), bundle.snapshotHash());
        return new ApprovalFixture(id, cycle);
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
