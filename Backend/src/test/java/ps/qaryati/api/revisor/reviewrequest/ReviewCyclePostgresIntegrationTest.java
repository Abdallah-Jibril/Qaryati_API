package ps.qaryati.api.revisor.reviewrequest;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.editor.villagedraft.application.VillageTargetReader;
import ps.qaryati.api.editor.villagedraft.domain.TargetType;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ApproveReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.RejectReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ResolveConflictRequest;
import ps.qaryati.api.revisor.reviewrequest.application.ConflictResolutionService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleException;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewApprovalService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewRejectionService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictResolutionType;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
class ReviewCyclePostgresIntegrationTest extends PostgresIntegrationTest
{
    private static final String REJECTED = "REJECTED";
    private static final String REQUEST_STATUS_SQL = "select status from village_content_requests where id=?";
    @Autowired JdbcTemplate jdbc;
    @Autowired ReviewCycleQueryService queries;
    @Autowired ReviewSnapshotService snapshots;
    @Autowired ReviewApprovalService approvals;
    @Autowired ReviewRejectionService rejections;
    @Autowired ConflictResolutionService conflictResolutions;
    @Autowired WebApplicationContext web;
    @Autowired VillageTargetReader catalog;
    private final JsonMapper json = JsonMapper.builder().build();
    private UUID reviewer, otherReviewer, village;

    @BeforeEach void seed()
    {
        // The shared disposable container retains immutable history from other integration tests.
        jdbc.execute("truncate table review_cycle_citation_assessments");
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
        request(REJECTED, reviewer, REJECTED, Instant.parse("2026-01-05T00:00:00Z"), false);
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
        UUID inactive = request(REJECTED, reviewer, REJECTED, Instant.now(), false);
        assertEquals("QRY-REV-003", assertThrows(ReviewCycleException.class,
                () -> queries.detail(reviewer, inactive)).getCode());
    }

    @Test void newVillageDraftRequiresRevisorAnExistingDraftAndAnActiveAssignment() throws Exception
    {
        var mvc = MockMvcBuilders.webAppContextSetup(web).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
        String route = "/api/v1/revisor/new-village-drafts/{villageId}";
        var assigned = jwt().jwt(token -> token.subject(reviewer.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_REVISOR"));
        var unassigned = jwt().jwt(token -> token.subject(otherReviewer.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_REVISOR"));
        var editor = jwt().authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
        mvc.perform(get(route, village)).andExpect(status().isUnauthorized());
        mvc.perform(get(route, village).with(editor)).andExpect(status().isForbidden());
        mvc.perform(get(route, "not-a-uuid").with(assigned)).andExpect(status().isBadRequest());

        seedApproval("UPDATE_VILLAGE", List.of());
        mvc.perform(get(route, village).with(assigned))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("QRY-REV-002"));
        var review = seedApproval("NEW_VILLAGE", List.of());
        mvc.perform(get(route, village).with(unassigned))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("QRY-REV-001"));
        mvc.perform(get(route, village).with(assigned))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("QRY-REV-003"));

        jdbc.update("update villages set status='DRAFT' where id=?", village);
        jdbc.update("update review_cycles set status='WITHDRAWN', withdrawn_at=now() where id=?", review.cycleId());
        mvc.perform(get(route, village).with(assigned)).andExpect(status().isConflict());
    }

    @Test void appliesSnapshotUpdatesAndAddsExactlyOnce() throws Exception
    {
        UUID eventId = UUID.randomUUID();
        var update = nameChange("Village", "Approved village");
        var add = new ContentChangeSnapshot(UUID.randomUUID(), "ADD", "HISTORICAL_EVENT", eventId,
                null, null, json.readTree("""
                        {"title":"Founded", "description":"Source-backed date", "startYear":1850, "datePrecision":"EXACT_YEAR"}
                        """), "Reviewed evidence", eventId.toString());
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
        assertEquals("Founded", jdbc.queryForObject("select title from historical_events where id=?", String.class, eventId));
        assertEquals("APPROVED", jdbc.queryForObject("select decision from review_cycles where id=?", String.class, review.cycleId()));
        assertEquals(2, jdbc.queryForObject("select count(*) from content_changes where request_id=? and applied_at is not null",
                Integer.class, review.requestId()));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='REVIEW_APPROVED' and correlation_id='approve-test'",
                Integer.class, review.requestId()));
        assertApprovalError("QRY-REV-003", reviewer, review.requestId(), review.input());
    }

    @Test void publishesNewVillageAndRejectsUnassignedOrStaleDecisions()
    {
        jdbc.update("update villages set status='DRAFT' where id=?", village);
        var review = seedApproval("NEW_VILLAGE", List.of(nameChange("Village", "Newly published")));

        assertApprovalError("QRY-REV-001", otherReviewer, review.requestId(), review.input());
        var stale = new ApproveReviewRequest(UUID.randomUUID(), null);
        assertApprovalError("QRY-REV-003", reviewer, review.requestId(), stale);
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
        assertApprovalError("QRY-REV-006", reviewer, review.requestId(), review.input());
        jdbc.update("delete from conflict_cases where id=?", conflict);
        jdbc.update("update villages set english_name='Already changed' where id=?", village);
        assertApprovalError("QRY-REV-005", reviewer, review.requestId(), review.input());
        assertEquals("PENDING_REVIEW", jdbc.queryForObject(REQUEST_STATUS_SQL,
                String.class, review.requestId()));
    }

    @Test void resolvesAConflictOnceForTheAssignedActiveReviewAndAuditsIt()
    {
        var change = nameChange("Village", "Sourced village name");
        var review = seedApproval("UPDATE_VILLAGE", List.of(change));
        UUID conflict = UUID.randomUUID();
        jdbc.update("insert into conflict_cases(id,village_id,conflict_key,status) values (?,?,?,'CONFIRMED')",
                conflict, village, change.conflictKey());
        jdbc.update("insert into conflict_case_changes values (?,?)", conflict, change.changeId());
        var command = new ResolveConflictRequest(review.cycleId(),
                ConflictResolutionType.PREFER_STRONGER_EVIDENCE, "The government census is the stronger source.");

        var result = conflictResolutions.resolve(reviewer, review.requestId(), conflict, command, "resolve-test");
        UUID requestId = review.requestId();

        assertAll(
                () -> assertEquals("RESOLVED", result.status().name()),
                () -> assertEquals("RESOLVED", jdbc.queryForObject(
                        "select status from conflict_cases where id=?", String.class, conflict)),
                () -> assertEquals(reviewer, jdbc.queryForObject(
                        "select resolved_by from conflict_cases where id=?", UUID.class, conflict)),
                () -> assertEquals(1, jdbc.queryForObject(
                        "select count(*) from audit_logs where entity_id=? and action='CONFLICT_RESOLVED' and correlation_id='resolve-test'",
                        Integer.class, conflict)));
        assertEquals("QRY-REV-008", assertThrows(ReviewCycleException.class,
                () -> conflictResolutions.resolve(reviewer, requestId, conflict, command, "duplicate")).getCode());
        assertEquals("QRY-REV-001", assertThrows(ReviewCycleException.class,
                () -> conflictResolutions.resolve(otherReviewer, requestId, conflict, command, "other")).getCode());
    }

    @Test void rollsBackConflictMutationWhenItsAuditWriteFails()
    {
        var change = nameChange("Village", "Rollback candidate");
        var review = seedApproval("UPDATE_VILLAGE", List.of(change));
        UUID conflict = UUID.randomUUID();
        jdbc.update("insert into conflict_cases(id,village_id,conflict_key,status) values (?,?,?,'POTENTIAL')",
                conflict, village, change.conflictKey());
        jdbc.update("insert into conflict_case_changes values (?,?)", conflict, change.changeId());
        var command = new ResolveConflictRequest(review.cycleId(), ConflictResolutionType.NOT_A_CONFLICT,
                "The records describe the same sourced value.");
        UUID requestId = review.requestId();
        String invalidCorrelationId = "x".repeat(101);

        assertThrows(DataIntegrityViolationException.class, () -> conflictResolutions.resolve(
                reviewer, requestId, conflict, command, invalidCorrelationId));

        assertEquals("POTENTIAL", jdbc.queryForObject(
                "select status from conflict_cases where id=?", String.class, conflict));
        assertEquals(0, jdbc.queryForObject(
                "select count(*) from audit_logs where entity_id=? and action='CONFLICT_RESOLVED'",
                Integer.class, conflict));
    }

    @Test void rollsBackAnEarlierUpdateWhenALaterChangeCannotBeApplied()
    {
        var update = nameChange("Village", "Name should roll back");
        UUID invalidChild = UUID.randomUUID();
        var add = new ContentChangeSnapshot(UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff"),
                "ADD", "HISTORICAL_EVENT", invalidChild, null, null,
                json.readTree("{\"title\":\"Incomplete event\"}"), "Incomplete", invalidChild.toString());
        var review = seedApproval("UPDATE_VILLAGE", List.of(update, add));

        assertApprovalError("QRY-REV-005", reviewer, review.requestId(), review.input());
        assertEquals("Village", jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
        assertEquals("IN_REVIEW", jdbc.queryForObject("select status from review_cycles where id=?", String.class, review.cycleId()));
        assertEquals(0, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='REVIEW_APPROVED'",
                Integer.class, review.requestId()));
    }

    @Test void rejectsOnceWithoutApplyingChangesAndAlertsAtTheEditorThreshold()
    {
        UUID editor = staff("EDITOR");
        jdbc.update("update staff_users set rejected_submission_count=9 where id=?", editor);
        var change = nameChange("Village", "Proposed name");
        var review = seedApproval("UPDATE_VILLAGE", List.of(change));
        UUID requestId = review.requestId();
        UUID cycleId = review.cycleId();
        jdbc.update("update village_content_requests set assigned_editor_id=? where id=?", editor, requestId);
        var before = queries.detail(reviewer, requestId);
        var rejection = new RejectReviewRequest(cycleId, "The source does not support the proposed name.");

        var result = rejections.reject(reviewer, requestId, rejection, "reject-test");

        assertEquals(cycleId, result.cycleId());
        assertEquals(rejection.reviewComment(), result.reviewComment());
        assertEquals(REJECTED, jdbc.queryForObject(REQUEST_STATUS_SQL,
                String.class, requestId));
        assertEquals(Map.of("status", REJECTED, "decision", REJECTED, "decision_reason",
                        rejection.reviewComment(), "snapshot_hash", before.snapshotHash()),
                jdbc.queryForMap("select status,decision,decision_reason,snapshot_hash from review_cycles where id=?", cycleId));
        assertNull(jdbc.queryForObject("select applied_at from content_changes where id=?", Instant.class, change.changeId()));
        assertEquals("Village", jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
        assertEquals(0, queries.queue(reviewer, 0, 20, ReviewQueueSort.NEWEST).totalElements());

        var duplicate = assertThrows(ReviewCycleException.class,
                () -> rejections.reject(reviewer, requestId, rejection, "duplicate-test"));
        assertEquals("QRY-REV-003", duplicate.getCode());
        assertApprovalError("QRY-REV-003", reviewer, requestId, review.input());
        assertEquals(10, jdbc.queryForObject("select rejected_submission_count from staff_users where id=?", Integer.class, editor));
        assertEquals("ACTIVE", jdbc.queryForObject("select account_status from staff_users where id=?", String.class, editor));
        assertEquals(1, jdbc.queryForObject("""
                select count(*) from system_alerts where target_user_id=? and type='EDITOR_REJECTION_THRESHOLD'
                """, Integer.class, editor));
        assertEquals(1, jdbc.queryForObject("""
                select count(*) from audit_logs where request_id=? and action='REVIEW_REJECTED'
                and actor_user_id=? and subject_user_id=? and correlation_id='reject-test'
                and after_data->>'reviewComment'=?
                """, Integer.class, requestId, reviewer, editor, rejection.reviewComment()));
    }

    @Test void rejectsDecisionsForAnotherRevisorOrAnOutdatedCycle()
    {
        var review = seedApproval("UPDATE_VILLAGE", List.of(nameChange("Village", "Submitted name")));
        UUID requestId = review.requestId();
        var current = new RejectReviewRequest(review.cycleId(), "Verify the source.");
        var outdated = new RejectReviewRequest(UUID.randomUUID(), current.reviewComment());

        var forbidden = assertThrows(ReviewCycleException.class,
                () -> rejections.reject(otherReviewer, requestId, current, "other-revisor"));
        assertEquals("QRY-REV-001", forbidden.getCode());
        var conflict = assertThrows(ReviewCycleException.class,
                () -> rejections.reject(reviewer, requestId, outdated, "outdated-cycle"));
        assertEquals("QRY-REV-003", conflict.getCode());
        assertEquals("PENDING_REVIEW", queries.detail(reviewer, requestId).requestStatus());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void recordsRejectionWhenTheAssignedEditorIsUnavailable(boolean unassigned)
    {
        var review = seedApproval("UPDATE_VILLAGE", List.of(nameChange("Village", "Revised name")));
        UUID assignedUser = unassigned ? null : reviewer;
        jdbc.update("update village_content_requests set assigned_editor_id=? where id=?",
                assignedUser, review.requestId());

        rejections.reject(reviewer, review.requestId(),
                new RejectReviewRequest(review.cycleId(), "Verify the source."), "reject-unavailable-editor");

        assertEquals(REJECTED, jdbc.queryForObject(REQUEST_STATUS_SQL,
                String.class, review.requestId()));
        assertEquals(0, jdbc.queryForObject("select rejected_submission_count from staff_users where id=?",
                Integer.class, reviewer));
    }

    @Test void approvesEverySupportedChildRecordUsingItsReviewedId()
    {
        var entries = List.of(
                addition(TargetType.VILLAGE_NAME, """
                        {"name":"Old name","language":"EN","type":"FORMER","note":null}
                        """),
                addition(TargetType.POPULATION_RECORD, """
                        {"populationValue":3800,"referenceYear":2017,"recordType":"CENSUS"}
                        """),
                addition(TargetType.LANDMARK, """
                        {"arabicName":"عين البلد","type":"SPRING","description":"Village spring"}
                        """),
                addition(TargetType.HERITAGE_ITEM, """
                        {"arabicName":"التطريز","type":"TRADITIONAL_CRAFT","description":"Embroidery"}
                        """),
                addition(TargetType.ECONOMIC_ACTIVITY, """
                        {"arabicName":"زراعة الزيتون","type":"AGRICULTURE","description":"Olive growing"}
                        """),
                addition(TargetType.PUBLIC_FACILITY, """
                        {"arabicName":"مدرسة القرية","type":"SCHOOL"}
                        """));
        var review = seedApproval("UPDATE_VILLAGE", entries);

        var result = approvals.approve(reviewer, review.requestId(), review.input(), "child-records");

        assertEquals(entries.size(), result.appliedChanges());
        for (var entry : entries)
        {
            var values = catalog.read(TargetType.valueOf(entry.targetType()), entry.targetRecordId(), village);
            entry.newValue().properties().forEach(field ->
                    assertEquals(field.getValue().asString(), values.path(field.getKey()).asString(), field.getKey()));
        }
    }

    @Test void appliesNullableAndNumericBaselinesAndUpdatesExistingChild()
    {
        jdbc.update("update villages set latitude=32.200000, longitude=35.200000 where id=?", village);
        UUID eventId = UUID.randomUUID();
        jdbc.update("""
                insert into historical_events(id,village_id,title,description,start_year,date_precision)
                values (?,?,'Historic event','Earlier description',1850,'EXACT_YEAR')
                """, eventId, village);
        var review = seedApproval("UPDATE_VILLAGE", List.of(
                fieldChange(TargetType.VILLAGE, village, "latitude", "32.2", "32.25"),
                fieldChange(TargetType.VILLAGE, village, "locationDescription", "null", "\"Village center\""),
                fieldChange(TargetType.HISTORICAL_EVENT, eventId, "startYear", "1850", "1855")));

        approvals.approve(reviewer, review.requestId(), review.input(), "typed-baselines");

        assertEquals("Village center",
                jdbc.queryForObject("select location_description from villages where id=?", String.class, village));
        assertEquals(0, jdbc.queryForObject("select latitude from villages where id=?", java.math.BigDecimal.class, village)
                .compareTo(new java.math.BigDecimal("32.25")));
        assertEquals(1855, jdbc.queryForObject("select start_year from historical_events where id=?", Integer.class, eventId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "PENDING_REVIEW"})
    void publishesNewVillageWithNoAdditionalChangesOrComment(String initialStatus)
    {
        jdbc.update("update villages set status=? where id=?", initialStatus, village);
        var review = seedApproval("NEW_VILLAGE", List.of());
        var input = new ApproveReviewRequest(review.cycleId(), null);

        var result = approvals.approve(reviewer, review.requestId(), input, "publish-village");

        assertEquals(0, result.appliedChanges());
        assertEquals("PUBLISHED", jdbc.queryForObject("select status from villages where id=?", String.class, village));
        assertNull(jdbc.queryForObject("select decision_reason from review_cycles where id=?", String.class, review.cycleId()));
    }

    @Test void rejectsMissingAndWithdrawnReviewCycles()
    {
        var review = seedApproval("UPDATE_VILLAGE", List.of(nameChange("Village", "Reviewed village")));
        assertApprovalError("QRY-REV-002", reviewer, UUID.randomUUID(), review.input());
        jdbc.update("update review_cycles set status='WITHDRAWN', withdrawn_at=now() where id=?", review.cycleId());
        assertApprovalError("QRY-REV-003", reviewer, review.requestId(), review.input());
        jdbc.update("delete from review_cycles where id=?", review.cycleId());
        assertApprovalError("QRY-REV-003", reviewer, review.requestId(), review.input());
    }

    @Test void rejectsAnIncompleteSetOfPendingChanges()
    {
        var change = nameChange("Village", "Reviewed village");
        var review = seedApproval("UPDATE_VILLAGE", List.of(change));
        jdbc.update("update content_changes set applied_at=now() where id=?", change.changeId());

        assertApprovalError("QRY-REV-005", reviewer, review.requestId(), review.input());
    }

    @Test void rejectsAnEmptyUpdateAndAnArchivedVillage()
    {
        var empty = seedApproval("UPDATE_VILLAGE", List.of());
        assertApprovalError("QRY-REV-005", reviewer, empty.requestId(), empty.input());
        var archived = seedApproval("NEW_VILLAGE", List.of());
        jdbc.update("update villages set status='ARCHIVED' where id=?", village);
        assertApprovalError("QRY-REV-005", reviewer, archived.requestId(), archived.input());
        var update = seedApproval("UPDATE_VILLAGE", List.of(nameChange("Village", "Reviewed village")));
        assertApprovalError("QRY-REV-005", reviewer, update.requestId(), update.input());
    }

    @Test void rejectsMissingTargetsAndRecordsFromAnotherVillage()
    {
        UUID missingEvent = UUID.randomUUID();
        var missing = seedApproval("UPDATE_VILLAGE", List.of(
                fieldChange(TargetType.HISTORICAL_EVENT, missingEvent, "title", "\"Historic event\"", "\"Edited title\"")));
        assertApprovalError("QRY-REV-005", reviewer, missing.requestId(), missing.input());

        UUID otherVillage = UUID.randomUUID();
        jdbc.update("""
                insert into villages(id,governorate_id,arabic_name,english_name,status)
                select ?,governorate_id,'قرية أخرى','Other village','PUBLISHED' from villages where id=?
                """, otherVillage, village);
        var otherRoot = seedApproval("UPDATE_VILLAGE", List.of(
                fieldChange(TargetType.VILLAGE, otherVillage, "englishName", "\"Other village\"", "\"Wrong village\"")));
        assertApprovalError("QRY-REV-005", reviewer, otherRoot.requestId(), otherRoot.input());
        UUID unrelatedEvent = UUID.randomUUID();
        jdbc.update("""
                insert into historical_events(id,village_id,title,description,start_year,date_precision)
                values (?,?,'Historic event','Earlier description',1850,'EXACT_YEAR')
                """, unrelatedEvent, otherVillage);
        var otherChild = seedApproval("UPDATE_VILLAGE", List.of(
                fieldChange(TargetType.HISTORICAL_EVENT, unrelatedEvent, "title", "\"Historic event\"", "\"Edited title\"")));
        assertApprovalError("QRY-REV-005", reviewer, otherChild.requestId(), otherChild.input());
    }

    @Test void rejectsInvalidSnapshotFieldsAndMismatchedNullOrNumericBaselines()
    {
        jdbc.update("update villages set latitude=32.2, longitude=35.2 where id=?", village);
        for (var change : List.of(
                fieldChange(TargetType.VILLAGE, village, "status", "\"PUBLISHED\"", "\"ARCHIVED\""),
                fieldChange(TargetType.VILLAGE, village, "englishName", "\"Village\"", "42"),
                fieldChange(TargetType.VILLAGE, village, "locationDescription", "\"Outdated description\"", "\"New description\""),
                fieldChange(TargetType.VILLAGE, village, "latitude", "32.3", "32.4"),
                fieldChange(TargetType.VILLAGE, village, "latitude", "null", "32.4")))
        {
            var review = seedApproval("UPDATE_VILLAGE", List.of(change));
            assertApprovalError("QRY-REV-005", reviewer, review.requestId(), review.input());
        }
    }

    @Test void rejectsAdditionsWithInvalidOrConflictingTargets()
    {
        var event = """
                {"title":"Historic event","description":"Recorded event","startYear":1850,"datePrecision":"EXACT_YEAR"}
                """;
        UUID eventId = UUID.randomUUID();
        jdbc.update("""
                insert into historical_events(id,village_id,title,description,start_year,date_precision)
                values (?,?,'Existing event','Stored description',1850,'EXACT_YEAR')
                """, eventId, village);
        var duplicate = addition(TargetType.HISTORICAL_EVENT, UUID.randomUUID(), null, event);

        for (var changes : List.of(
                List.of(addition(TargetType.HISTORICAL_EVENT, null, null, event)),
                List.of(addition(TargetType.VILLAGE, village, null, event)),
                List.of(addition(TargetType.HISTORICAL_EVENT, UUID.randomUUID(), "title", event)),
                List.of(addition(TargetType.HISTORICAL_EVENT, eventId, null, event)),
                List.of(addition(TargetType.HISTORICAL_EVENT, "42")),
                List.of(duplicate, addition(TargetType.HISTORICAL_EVENT, duplicate.targetRecordId(), null, event))))
        {
            var review = seedApproval("UPDATE_VILLAGE", changes);
            assertApprovalError("QRY-REV-005", reviewer, review.requestId(), review.input());
        }
        assertEquals("Existing event",
                jdbc.queryForObject("select title from historical_events where id=?", String.class, eventId));
        assertFalse(catalog.targetExists(TargetType.HISTORICAL_EVENT, duplicate.targetRecordId()));
    }

    private ContentChangeSnapshot addition(TargetType type, String proposed)
    {
        return addition(type, UUID.randomUUID(), null, proposed);
    }

    private ContentChangeSnapshot addition(TargetType type, UUID targetId, String field, String proposed)
    {
        UUID changeId = UUID.randomUUID();
        return new ContentChangeSnapshot(changeId, "ADD", type.name(), targetId, field,
                null, json.readTree(proposed), "Verified catalog entry", changeId.toString());
    }

    private ContentChangeSnapshot fieldChange(TargetType type, UUID targetId, String field,
                                              String previous, String proposed)
    {
        return new ContentChangeSnapshot(UUID.randomUUID(), "UPDATE", type.name(), targetId, field,
                json.readTree(previous), json.readTree(proposed), "Verified update", targetId + ":" + field);
    }

    private ContentChangeSnapshot nameChange(String previous, String proposed)
    {
        return new ContentChangeSnapshot(UUID.randomUUID(), "UPDATE", "VILLAGE", village, "englishName",
                json.getNodeFactory().stringNode(previous), json.getNodeFactory().stringNode(proposed),
                "Verified name", village + ":name");
    }

    private void assertApprovalError(String code, UUID actor, UUID requestId, ApproveReviewRequest input)
    {
        var failure = assertThrows(ReviewCycleException.class,
                () -> approvals.approve(actor, requestId, input, "approval-test"));
        assertEquals(code, failure.getCode());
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
        String decision = REJECTED.equals(cycleStatus) ? REJECTED : null;
        String reason = REJECTED.equals(cycleStatus) ? "Correction required" : null;
        Instant decided = REJECTED.equals(cycleStatus) ? submittedAt.plusSeconds(1) : null;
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
