package ps.qaryati.api.editor.withdrawal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.editor.villagedraft.application.VillageDraftService;
import ps.qaryati.api.editor.villagedraft.application.VillageSubmissionService;
import ps.qaryati.api.editor.villagedraft.api.dto.SaveVillageDraftRequest;
import ps.qaryati.api.editor.withdrawal.application.EditorWithdrawalService;
import ps.qaryati.api.editorial.dashboard.infrastructure.EditorDashboardRepository;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.revisor.citationassessment.application.CitationAssessmentCommandService;
import ps.qaryati.api.revisor.citationassessment.application.CitationAssessmentAuthorizationException;
import ps.qaryati.api.revisor.citationassessment.application.CitationAssessmentNotFoundException;
import ps.qaryati.api.revisor.citationassessment.application.CitationAssessmentStateException;
import ps.qaryati.api.revisor.citationassessment.api.dto.AssessCitationRequest;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.editor.withdrawal.infrastructure.WithdrawalRepository;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class EditorWithdrawalPostgresTest
{
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("edt09_isolated").withUsername("edt09_test").withPassword("edt09_test");

    @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("JWT_SECRET", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("PASSWORD_SETUP_ENCRYPTION_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }

    @MockitoBean PasswordSetupEmailSender passwordSetupEmailSender;
    @MockitoSpyBean AuditLogRepository audit;
    @Autowired JdbcTemplate jdbc;
    @Autowired EditorWithdrawalService withdrawals;
    @Autowired VillageDraftService drafts;
    @Autowired VillageSubmissionService submissions;
    @Autowired ObjectMapper json;
    @Autowired ReviewCycleQueryService reviews;
    @Autowired CitationAssessmentCommandService assessments;
    @Autowired WithdrawalRepository withdrawalRows;
    @Autowired EditorDashboardRepository dashboard;

    @Test void withdrawalPreservesSnapshotAndRemovesReviewQueueEntry()
    {
        var seed = seed();
        assertEquals(1, dashboard.counts(seed.editor()).pendingReview());
        var response = withdrawals.withdraw(seed.editor(), seed.request(), "مصدر غير صحيح", 0, "edt09-test");
        assertEquals("DRAFT", response.status());
        assertEquals(1, response.version());
        assertEquals("WITHDRAWN", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, seed.cycle()));
        assertNotNull(jdbc.queryForObject("select withdrawn_at from review_cycles where id=?",
                java.time.OffsetDateTime.class, seed.cycle()));
        assertEquals("{}", jdbc.queryForObject("select content_snapshot::text from review_cycles where id=?",
                String.class, seed.cycle()));
        assertEquals(1, jdbc.queryForObject("select current_review_cycle from village_content_requests where id=?",
                Integer.class, seed.request()));
        assertTrue(reviews.queue(seed.revisor(), 0, 20, ReviewQueueSort.NEWEST).content().stream()
                .noneMatch(item -> item.requestId().equals(seed.request())));
        assertEquals(0, dashboard.counts(seed.editor()).pendingReview());
        assertEquals(1, dashboard.counts(seed.editor()).updateDrafts());
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_WITHDRAWN'",
                Long.class, seed.request()));
        assertEquals("PUBLISHED", jdbc.queryForObject("select status from villages where id=?", String.class, seed.village()));
        UUID editorId = seed.editor();
        UUID requestId = seed.request();
        UUID anotherEditorId = UUID.randomUUID();
        assertEquals(409, assertThrows(DraftException.class, () -> withdrawals.withdraw(
                editorId, requestId, "Again", 1, "edt09-test")).getStatus().value());
        assertEquals(404, assertThrows(DraftException.class, () -> withdrawals.withdraw(
                anotherEditorId, requestId, "Other editor", 1, "edt09-test")).getStatus().value());
    }

    @Test void auditFailureRollsBackBothTransitions()
    {
        var seed = seed();
        doThrow(new IllegalStateException("audit failed")).when(audit).insert(any());
        UUID editorId = seed.editor();
        UUID requestId = seed.request();
        try
        {
            assertThrows(RuntimeException.class, () -> withdrawals.withdraw(
                    editorId, requestId, "Wrong source", 0, "edt09-test"));
            assertEquals("PENDING_REVIEW", jdbc.queryForObject("select status from village_content_requests where id=?",
                    String.class, seed.request()));
            assertEquals("IN_REVIEW", jdbc.queryForObject("select status from review_cycles where id=?",
                    String.class, seed.cycle()));
        }
        finally { reset(audit); }
    }

    @Test void concurrentWithdrawalsAllowOnlyOneTransition() throws Exception
    {
        var seed = seed();
        var start = new CountDownLatch(1);
        try (var workers = Executors.newFixedThreadPool(2))
        {
            java.util.concurrent.Callable<Integer> attempt = () -> {
                if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Workers did not start");
                try
                {
                    withdrawals.withdraw(seed.editor(), seed.request(), "Wrong source", 0, "edt09-concurrent");
                    return 200;
                }
                catch (DraftException conflict) { return conflict.getStatus().value(); }
            };
            var first = workers.submit(attempt);
            var second = workers.submit(attempt);
            start.countDown();
            assertEquals(Set.of(200, 409), Set.of(first.get(20, TimeUnit.SECONDS),
                    second.get(20, TimeUnit.SECONDS)));
        }
        assertEquals("DRAFT", jdbc.queryForObject(
                "select status from village_content_requests where id=?", String.class, seed.request()));
        assertEquals("WITHDRAWN", jdbc.queryForObject(
                "select status from review_cycles where id=?", String.class, seed.cycle()));
        assertEquals(1L, jdbc.queryForObject(
                "select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_WITHDRAWN'",
                Long.class, seed.request()));
    }

    @Test void existingDraftReturnsConflictWithoutChangingPendingReview()
    {
        var seed = seed();
        UUID second = UUID.randomUUID();
        jdbc.update("""
                insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,
                  current_review_cycle,title) values (?,?,?,?,'UPDATE_VILLAGE','DRAFT',0,'Second draft')
                """, second, seed.village(), seed.editor(), seed.editor());

        UUID editorId = seed.editor();
        UUID requestId = seed.request();
        var failure = assertThrows(DraftException.class, () -> withdrawals.withdraw(
                editorId, requestId, "Wrong source", 0, "edt09-test"));
        assertEquals(409, failure.getStatus().value());
        assertEquals("QRY-EDT-DRAFT-ALREADY-EXISTS", failure.getCode());
        assertEquals("PENDING_REVIEW", jdbc.queryForObject("select status from village_content_requests where id=?",
                String.class, seed.request()));
        assertEquals("IN_REVIEW", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, seed.cycle()));
        assertEquals(0L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_WITHDRAWN'",
                Long.class, seed.request()));
    }

    @Test void withdrawalAfterCitationAssessmentPreservesAssessmentAndHistory()
    {
        UUID editor = staff("EDITOR"), revisor = staff("REVISOR"), governorate = UUID.randomUUID();
        UUID village = UUID.randomUUID(), source = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,?,?,'PUBLISHED')",
                village, governorate, "Village", "Village");
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
        var draft = drafts.save(editor, village, json.readValue("{\"changes\":["
                + change(village, source, "Proposal") + "]}", SaveVillageDraftRequest.class), "edt09-test").draft();
        var submitted = submissions.submit(editor, draft.requestId(), draft.version(), revisor, "edt09-test");
        UUID citationId = draft.changes().getFirst().citations().getFirst().citationId();
        UUID firstCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, draft.requestId());
        String firstContent = jdbc.queryForObject("select content_snapshot::text from review_cycles where id=?",
                String.class, firstCycle);
        String firstSources = jdbc.queryForObject("select source_snapshot::text from review_cycles where id=?",
                String.class, firstCycle);
        assessments.assess(revisor, citationId, new AssessCitationRequest(EvidenceStatus.ACCEPTED, "Checked"),
                "edt09-test");

        var withdrawn = withdrawals.withdraw(editor, draft.requestId(), "Need correction", submitted.version(),
                "edt09-test");
        assertEquals("DRAFT", withdrawn.status());
        assertEquals("WITHDRAWN", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, withdrawn.reviewCycleId()));
        assertEquals("PENDING", jdbc.queryForObject("select evidence_status from source_citations where id=?",
                String.class, citationId));
        assertNull(jdbc.queryForObject("select assessed_by from source_citations where id=?",
                UUID.class, citationId));
        assertNull(jdbc.queryForObject("select assessment_note from source_citations where id=?",
                String.class, citationId));
        assertNull(jdbc.queryForObject("select assessed_at from source_citations where id=?",
                java.time.OffsetDateTime.class, citationId));
        assertEquals("ACCEPTED", jdbc.queryForObject("""
                select evidence_status from review_cycle_citation_assessments
                where review_cycle_id=? and citation_id=?
                """, String.class, firstCycle, citationId));
        assertEquals(revisor, jdbc.queryForObject("""
                select assessed_by from review_cycle_citation_assessments
                where review_cycle_id=? and citation_id=?
                """, UUID.class, firstCycle, citationId));
        assertNotNull(jdbc.queryForObject("""
                select citation_snapshot::text from review_cycle_citation_assessments
                where review_cycle_id=? and citation_id=?
                """, String.class, firstCycle, citationId));
        assertNotNull(jdbc.queryForObject("""
                select source_snapshot::text from review_cycle_citation_assessments
                where review_cycle_id=? and citation_id=?
                """, String.class, firstCycle, citationId));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?",
                Long.class, draft.requestId()));

        var resubmitted = submissions.submit(editor, draft.requestId(), withdrawn.version(), revisor, "edt09-test");
        assertEquals("PENDING_REVIEW", resubmitted.status());
        assertEquals(2, jdbc.queryForObject("select current_review_cycle from village_content_requests where id=?",
                Integer.class, draft.requestId()));
        assertEquals("PENDING", jdbc.queryForObject("select evidence_status from source_citations where id=?",
                String.class, citationId));
        assertNull(jdbc.queryForObject("select assessed_by from source_citations where id=?",
                UUID.class, citationId));
        assertNull(jdbc.queryForObject("select assessment_note from source_citations where id=?",
                String.class, citationId));
        assertNull(jdbc.queryForObject("select assessed_at from source_citations where id=?",
                java.time.OffsetDateTime.class, citationId));
        assertEquals("WITHDRAWN", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, firstCycle));
        assertEquals(firstContent, jdbc.queryForObject("select content_snapshot::text from review_cycles where id=?",
                String.class, firstCycle));
        assertEquals(firstSources, jdbc.queryForObject("select source_snapshot::text from review_cycles where id=?",
                String.class, firstCycle));
        assertEquals(2L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?",
                Long.class, draft.requestId()));
        assertEquals(1L, jdbc.queryForObject("""
                select count(*) from review_cycle_citation_assessments
                where review_cycle_id=? and citation_id=?
                """, Long.class, firstCycle, citationId));
        UUID secondCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=2",
                UUID.class, draft.requestId());
        assertEquals(0L, jdbc.queryForObject("select count(*) from review_cycle_citation_assessments where review_cycle_id=?",
                Long.class, secondCycle));
    }

    @Test void decidedCycleCannotBeWithdrawn()
    {
        var seed = seed();
        jdbc.update("""
                update review_cycles set status='REJECTED', decision='REJECTED', decision_reason='Missing source',
                  decided_at=now() where id=?
                """, seed.cycle());
        assertNotNull(withdrawalRows.lockCycle(seed.request(), 1).orElseThrow().decidedAt());
        UUID editorId = seed.editor();
        UUID requestId = seed.request();
        assertEquals("QRY-EDT-CANNOT-WITHDRAW", assertThrows(DraftException.class, () ->
                withdrawals.withdraw(editorId, requestId, "No", 0, "edt09-test")).getCode());
    }

    @Test void concurrentCitationAssessmentAndWithdrawalLeaveNoLateAssessment() throws Exception
    {
        UUID editor = staff("EDITOR"), revisor = staff("REVISOR"), governorate = UUID.randomUUID();
        UUID village = UUID.randomUUID(), source = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,?,?,'PUBLISHED')",
                village, governorate, "Village", "Village");
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
        var draft = drafts.save(editor, village, json.readValue("{\"changes\":["
                + change(village, source, "Proposal") + "]}", SaveVillageDraftRequest.class), "edt09-test").draft();
        var submitted = submissions.submit(editor, draft.requestId(), draft.version(), revisor, "edt09-test");
        UUID citationId = draft.changes().getFirst().citations().getFirst().citationId();
        UUID cycleId = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, draft.requestId());

        try (var workers = Executors.newVirtualThreadPerTaskExecutor())
        {
            var start = new CountDownLatch(1);
            var assessment = workers.submit(() -> {
                start.await();
                try
                {
                    assessments.assess(revisor, citationId,
                            new AssessCitationRequest(EvidenceStatus.ACCEPTED, "Checked"), "edt09-race");
                    return true;
                }
                catch (CitationAssessmentAuthorizationException | CitationAssessmentNotFoundException
                       | CitationAssessmentStateException _)
                { return false; }
            });
            var withdrawal = workers.submit(() -> {
                start.await();
                return withdrawals.withdraw(editor, draft.requestId(), "Correction needed",
                        submitted.version(), "edt09-race");
            });
            start.countDown();
            assertEquals("DRAFT", withdrawal.get(15, TimeUnit.SECONDS).status());
            boolean assessedBeforeWithdrawal = assessment.get(15, TimeUnit.SECONDS);
            assertEquals(assessedBeforeWithdrawal ? 1L : 0L, jdbc.queryForObject("""
                    select count(*) from review_cycle_citation_assessments
                    where review_cycle_id=? and citation_id=?
                    """, Long.class, cycleId, citationId));
        }
        assertEquals("WITHDRAWN", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, cycleId));
        assertEquals("PENDING", jdbc.queryForObject("select evidence_status from source_citations where id=?",
                String.class, citationId));
        assertNull(jdbc.queryForObject("select assessed_by from source_citations where id=?",
                UUID.class, citationId));
        assertNull(jdbc.queryForObject("select assessed_at from source_citations where id=?",
                java.time.OffsetDateTime.class, citationId));
    }

    @Test void concurrentWithdrawalsProduceOneTransitionAndOneAuditEvent() throws Exception
    {
        var seed = seed();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor())
        {
            var start = new CountDownLatch(1);
            var first = executor.submit(() -> concurrentWithdraw(seed, start));
            var second = executor.submit(() -> concurrentWithdraw(seed, start));
            start.countDown();
            var outcomes = java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(1, outcomes.stream().filter("DRAFT"::equals).count());
            assertEquals(1, outcomes.stream().filter("QRY-EDT-STALE-VERSION"::equals).count());
        }
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_WITHDRAWN'",
                Long.class, seed.request()));
        assertEquals("WITHDRAWN", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, seed.cycle()));
    }

    @Test void concurrentSecondDraftCreationAndWithdrawalHaveOneWinner() throws Exception
    {
        var seed = seed();
        UUID second = UUID.randomUUID();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor())
        {
            var start = new CountDownLatch(1);
            var withdrawal = executor.submit(() -> concurrentWithdraw(seed, start));
            var creation = executor.submit(() -> {
                start.await();
                try
                {
                    jdbc.update("""
                            insert into village_content_requests(id,village_id,created_by_staff_id,
                              assigned_editor_id,type,status,current_review_cycle,title)
                            values (?,?,?,?,'UPDATE_VILLAGE','DRAFT',0,'Concurrent draft')
                            """, second, seed.village(), seed.editor(), seed.editor());
                    return "CREATED";
                }
                catch (DataIntegrityViolationException _) { return "CONFLICT"; }
            });
            start.countDown();
            String withdrawalOutcome = withdrawal.get(15, TimeUnit.SECONDS);
            String creationOutcome = creation.get(15, TimeUnit.SECONDS);
            assertTrue(("DRAFT".equals(withdrawalOutcome) && "CONFLICT".equals(creationOutcome))
                    || ("QRY-EDT-DRAFT-ALREADY-EXISTS".equals(withdrawalOutcome)
                    && "CREATED".equals(creationOutcome)));
            assertEquals("DRAFT".equals(withdrawalOutcome) ? "DRAFT" : "PENDING_REVIEW",
                    jdbc.queryForObject("select status from village_content_requests where id=?",
                            String.class, seed.request()));
            assertEquals("DRAFT".equals(withdrawalOutcome) ? "WITHDRAWN" : "IN_REVIEW",
                    jdbc.queryForObject("select status from review_cycles where id=?", String.class, seed.cycle()));
            assertEquals("DRAFT".equals(withdrawalOutcome) ? 1L : 0L,
                    jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_WITHDRAWN'",
                            Long.class, seed.request()));
        }
    }

    private String concurrentWithdraw(Seed seed, CountDownLatch start) throws InterruptedException
    {
        start.await();
        try
        {
            return withdrawals.withdraw(seed.editor(), seed.request(), "Wrong source", 0, "edt09-race").status();
        }
        catch (DraftException failure) { return failure.getCode(); }
    }

    @Test void withdrawnDraftCanBeCorrectedAndSubmittedAsNextCycle()
    {
        UUID editor = staff("EDITOR"), revisor = staff("REVISOR"), governorate = UUID.randomUUID();
        UUID village = UUID.randomUUID(), source = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,?,?,'PUBLISHED')",
                village, governorate, "Village", "Village");
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
        String original = change(village, source, "Original proposal");
        var draft = drafts.save(editor, village, json.readValue("{\"changes\":[" + original + "]}",
                SaveVillageDraftRequest.class), "edt09-test").draft();
        var first = submissions.submit(editor, draft.requestId(), draft.version(), revisor, "edt09-test");
        UUID firstCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, draft.requestId());
        var withdrawn = withdrawals.withdraw(editor, draft.requestId(), "Correction needed", first.version(), "edt09-test");

        String correction = change(village, source, "Corrected proposal");
        var corrected = drafts.save(editor, village, json.readValue("{\"requestId\":\"" + draft.requestId()
                + "\",\"expectedVersion\":" + withdrawn.version() + ",\"changes\":[" + correction + "]}",
                SaveVillageDraftRequest.class), "edt09-test").draft();
        var second = submissions.submit(editor, draft.requestId(), corrected.version(), revisor, "edt09-test");

        assertEquals(draft.requestId(), second.submissionId());
        assertEquals("PENDING_REVIEW", second.status());
        assertEquals(2, jdbc.queryForObject("select current_review_cycle from village_content_requests where id=?",
                Integer.class, draft.requestId()));
        assertEquals(2L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?",
                Long.class, draft.requestId()));
        assertEquals("WITHDRAWN", jdbc.queryForObject("select status from review_cycles where id=?",
                String.class, firstCycle));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycles where request_id=? and status='IN_REVIEW'",
                Long.class, draft.requestId()));
        assertEquals("PUBLISHED", jdbc.queryForObject("select status from villages where id=?", String.class, village));
    }

    private static String change(UUID village, UUID source, String newValue)
    {
        return "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village
                + "\",\"fieldName\":\"englishName\",\"newValue\":\"" + newValue
                + "\",\"citations\":[{\"sourceId\":\"" + source + "\"}]}";
    }

    private Seed seed()
    {
        UUID editor = staff("EDITOR"), revisor = staff("REVISOR"), governorate = UUID.randomUUID();
        UUID village = UUID.randomUUID(), request = UUID.randomUUID(), cycle = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,? ,?,'PUBLISHED')",
                village, governorate, "Village", "Village");
        jdbc.update("""
                insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,type,status,
                  current_review_cycle,title,submitted_at) values (?,?,?,?,'UPDATE_VILLAGE','PENDING_REVIEW',1,'Test',now())
                """, request, village, editor, editor);
        jdbc.update("""
                insert into review_cycles(id,request_id,reviewer_id,cycle_number,status,submitted_at,
                  content_snapshot,source_snapshot,snapshot_hash)
                values (?,?,?,1,'IN_REVIEW',now(),'{}'::jsonb,'{}'::jsonb,'test-hash')
                """, cycle, request, revisor);
        return new Seed(editor, revisor, village, request, cycle);
    }

    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) values (?,?,'Staff',?,'unused',?)",
                id, id, id + "@example.test", role);
        return id;
    }

    private record Seed(UUID editor, UUID revisor, UUID village, UUID request, UUID cycle) {}
}
