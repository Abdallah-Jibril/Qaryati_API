package ps.qaryati.api.editor.villagedraft.infrastructure;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.application.*;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ApproveReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewApprovalService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.citationassessment.infrastructure.CitationAssessmentQueryRepository;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import tools.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class VillageSubmissionPostgresIntegrationTest
{
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("edt06_isolated").withUsername("edt06_test").withPassword("edt06_test");
    @DynamicPropertySource static void isolatedDatasource(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.sql.init.mode", () -> "never");
        registry.add("JWT_SECRET", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("PASSWORD_SETUP_ENCRYPTION_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }
    @MockitoBean PasswordSetupEmailSender passwordSetupEmailSender;
    @Autowired VillageDraftService drafts;
    @Autowired VillageSubmissionService submissions;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired ReviewCycleQueryService reviewQueries;
    @Autowired ReviewApprovalService approvals;
    @Autowired CitationAssessmentQueryRepository assessmentQueries;
    @MockitoSpyBean AuditLogRepository audit;
    @MockitoSpyBean SubmissionReviewCycleWriter cycles;
    private UUID owner, other, revisor, village, source;

    @BeforeEach void seed()
    {
        owner = staff(); other = staff(); revisor = staff("REVISOR"); village = UUID.randomUUID(); source = UUID.randomUUID();
        UUID governorate = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0,8).toUpperCase(Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) values (?,?,'Published Arabic','Published English','PUBLISHED')",
                village, governorate);
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
    }
    @AfterEach void resetSpy() { reset(audit, cycles); }
    private UUID staff() { return staff("EDITOR"); }
    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) values (?,?,'Editor',?,'unused',?)",
                id, id, id + "@example.test", role);
        return id;
    }
    private VillageDraftResponse draft(String changes)
    {
        return drafts.save(owner, village, json.readValue("{\"changes\":" + changes + "}", SaveVillageDraftRequest.class),
                "edt06-test").draft();
    }
    private String validChange()
    {
        return "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\",\"fieldName\":\"englishName\",\"newValue\":\"Proposed English\",\"citations\":[{\"sourceId\":\"" + source + "\"}]}";
    }
    private DraftException failure(UUID editor, UUID id, long version)
    { return assertThrows(DraftException.class, () -> submissions.submit(editor, id, version, revisor, "edt06-test")); }

    @Test void submitsAndPreservesProposalPublishedVillageAndAudit()
    {
        var draft = draft("[" + validChange() + "]");
        UUID changeId = draft.changes().getFirst().changeId();
        UUID citationId = draft.changes().getFirst().citations().getFirst().citationId();
        var result = submissions.submit(owner, draft.requestId(), draft.version(), revisor, "edt06-test");
        assertEquals(draft.requestId(), result.submissionId());
        assertEquals("PENDING_REVIEW", result.status());
        assertEquals(draft.version() + 1, result.version());
        assertNotNull(result.submittedAt());
        assertEquals("Published English", jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
        assertEquals(changeId, jdbc.queryForObject("select id from content_changes where request_id=?", UUID.class, draft.requestId()));
        assertEquals(citationId, jdbc.queryForObject("select id from source_citations where content_change_id=?", UUID.class, changeId));
        assertNull(jdbc.queryForObject("select applied_at from content_changes where id=?", java.time.Instant.class, changeId));
        assertEquals(1, jdbc.queryForObject("select current_review_cycle from village_content_requests where id=?", Integer.class, draft.requestId()));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycles where request_id=? and reviewer_id=? and status='IN_REVIEW'", Long.class, draft.requestId(), revisor));
        assertEquals(draft.requestId(), reviewQueries.queue(revisor, 0, 20, ReviewQueueSort.NEWEST)
                .content().stream().filter(item -> item.requestId().equals(draft.requestId())).findFirst().orElseThrow().requestId());
        assertEquals(changeId, reviewQueries.detail(revisor, draft.requestId()).contentSnapshot()
                .changes().getFirst().changeId());
        assertEquals(citationId, reviewQueries.detail(revisor, draft.requestId()).sourceSnapshot()
                .citations().getFirst().citationId());
        assertTrue(assessmentQueries.findAssigned(revisor, EvidenceStatus.PENDING, 0, 100).stream()
                .anyMatch(item -> item.citationId().equals(citationId)));
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_SUBMITTED' and actor_user_id=? and correlation_id='edt06-test' and before_data->>'status'='DRAFT' and after_data->>'status'='PENDING_REVIEW'", Long.class, draft.requestId(), owner));
        assertEquals(409, failure(owner, draft.requestId(), result.version()).getStatus().value());
        SaveVillageDraftRequest attemptedEdit = json.readValue("{\"requestId\":\"" + draft.requestId() + "\",\"expectedVersion\":" + result.version() + ",\"changes\":[]}", SaveVillageDraftRequest.class);
        assertEquals(409, assertThrows(DraftException.class, () -> drafts.save(owner, village,
                attemptedEdit, "edt06-test")).getStatus().value());
    }

    @Test void approvesTheSnapshotCreatedByEditorSubmission()
    {
        var draft = draft("[" + validChange() + "]");
        var submitted = submissions.submit(owner, draft.requestId(), draft.version(), revisor, "edt06-test");
        var review = reviewQueries.detail(revisor, submitted.submissionId());

        var approval = approvals.approve(revisor, review.requestId(),
                new ApproveReviewRequest(review.reviewCycleId(), "Verified"), "review-test");

        assertEquals(review.reviewCycleId(), approval.cycleId());
        assertEquals(1, approval.appliedChanges());
        assertEquals("Proposed English",
                jdbc.queryForObject("select english_name from villages where id=?", String.class, village));
        assertEquals("APPROVED", jdbc.queryForObject("select status from village_content_requests where id=?",
                String.class, review.requestId()));
    }

    @Test void rejectsEmptyIncompleteMissingUnownedAndStale()
    {
        var empty = draft("[]");
        assertEquals(400, failure(owner, empty.requestId(), 0).getStatus().value());
        assertEquals(404, failure(other, empty.requestId(), 0).getStatus().value());
        assertEquals(404, failure(owner, UUID.randomUUID(), 0).getStatus().value());
        jdbc.update("update village_content_requests set status='CLOSED',closed_at=now() where id=?", empty.requestId());
        var incomplete = draft("[{\"operation\":\"ADD\",\"targetType\":\"LANDMARK\",\"targetId\":\"" + UUID.randomUUID() + "\",\"newValue\":{\"arabicName\":\"Test\"}}]");
        assertEquals(400, failure(owner, incomplete.requestId(), 0).getStatus().value());
        jdbc.update("update village_content_requests set status='CLOSED',closed_at=now() where id=?", incomplete.requestId());
        var valid = draft("[" + validChange() + "]");
        assertEquals("QRY-EDT-STALE-VERSION", failure(owner, valid.requestId(), 1).getCode());
    }

    @Test void requiresSupportingSourceAndEligibleRevisor()
    {
        var withoutCitation = draft("[{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\",\"fieldName\":\"englishName\",\"newValue\":\"Proposed\"}]");
        assertEquals(400, failure(owner, withoutCitation.requestId(), 0).getStatus().value());
        jdbc.update("update village_content_requests set status='CLOSED',closed_at=now() where id=?", withoutCitation.requestId());
        var valid = draft("[" + validChange() + "]");
        UUID requestId = valid.requestId();
        UUID unknownRevisor = UUID.randomUUID();
        assertEquals(400, assertThrows(DraftException.class,
                () -> submissions.submit(owner, requestId, 0, other, "edt06-test")).getStatus().value());
        assertEquals(400, assertThrows(DraftException.class,
                () -> submissions.submit(owner, requestId, 0, unknownRevisor, "edt06-test")).getStatus().value());
        jdbc.update("update staff_users set account_status='SUSPENDED' where id=?", revisor);
        assertEquals(400, failure(owner, valid.requestId(), 0).getStatus().value());
        jdbc.update("update staff_users set account_status='ACTIVE', account_locked=true, locked_at=now() where id=?", revisor);
        assertEquals(400, failure(owner, valid.requestId(), 0).getStatus().value());
        assertEquals("DRAFT", jdbc.queryForObject("select status from village_content_requests where id=?", String.class, valid.requestId()));
    }

    @Test void rejectsProposalWhenOnlyOneOfTwoChangesHasCitation()
    {
        String unsourced = "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village
                + "\",\"fieldName\":\"historicalOverview\",\"newValue\":\"History\"}";
        var draft = draft("[" + validChange() + "," + unsourced + "]");
        var error = failure(owner, draft.requestId(), draft.version());
        assertEquals(400, error.getStatus().value());
        assertEquals("DRAFT", jdbc.queryForObject("select status from village_content_requests where id=?",
                String.class, draft.requestId()));
        assertEquals(0L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?",
                Long.class, draft.requestId()));
    }

    @Test void auditFailureRollsBackSubmission()
    {
        var draft = draft("[" + validChange() + "]");
        doThrow(new IllegalStateException("test audit failure")).when(audit).insert(any());
        UUID requestId = draft.requestId();
        assertThrows(RuntimeException.class, () -> submissions.submit(owner, requestId, 0, revisor, "edt06-test"));
        assertEquals("DRAFT", jdbc.queryForObject("select status from village_content_requests where id=?", String.class, draft.requestId()));
        assertEquals(0L, jdbc.queryForObject("select version from village_content_requests where id=?", Long.class, draft.requestId()));
    }

    @Test void cycleFailureRollsBackStatusVersionAndAudit()
    {
        var draft = draft("[" + validChange() + "]");
        doThrow(new IllegalStateException("cycle write failed")).when(cycles)
                .create(any(), any(), anyInt(), any(), any());
        UUID requestId = draft.requestId();
        assertThrows(RuntimeException.class, () -> submissions.submit(owner, requestId, 0, revisor, "edt06-test"));
        assertEquals("DRAFT", jdbc.queryForObject("select status from village_content_requests where id=?", String.class, draft.requestId()));
        assertEquals(0L, jdbc.queryForObject("select version from village_content_requests where id=?", Long.class, draft.requestId()));
        assertEquals(0, jdbc.queryForObject("select current_review_cycle from village_content_requests where id=?", Integer.class, draft.requestId()));
        assertEquals(0L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, draft.requestId()));
    }

    @Test void rejectsInvalidWorkflowAndPersistedValue()
    {
        var draft = draft("[" + validChange() + "]");
        UUID change = draft.changes().getFirst().changeId();
        jdbc.update("update content_changes set new_value='42'::jsonb where id=?", change);
        assertEquals(400, failure(owner, draft.requestId(), 0).getStatus().value());
        jdbc.update("update village_content_requests set status='CLOSED',closed_at=now() where id=?", draft.requestId());
        assertEquals("QRY-EDT-NOT-DRAFT", failure(owner, draft.requestId(), 0).getCode());
    }

    @Test void concurrentSubmissionHasOneWinner() throws Exception
    {
        var draft = draft("[" + validChange() + "]");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        try
        {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i=0; i<2; i++) results.add(pool.submit(() -> {
                gate.await();
                try { submissions.submit(owner, draft.requestId(), 0, revisor, "edt06-race"); return true; }
                catch (DraftException ex) { assertEquals(409, ex.getStatus().value()); return false; }
            }));
            gate.countDown();
            assertEquals(1, results.stream().filter(f -> {
                try { return f.get(30, TimeUnit.SECONDS); } catch (Exception ex) { throw new RuntimeException(ex); }
            }).count());
        }
        finally { pool.shutdownNow(); }
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? and action='CONTENT_REQUEST_SUBMITTED'", Long.class, draft.requestId()));
    }

    @Test void concurrentEditAndSubmissionUseTheSameVersionGateway() throws Exception
    {
        var draft = draft("[" + validChange() + "]");
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        try
        {
            Future<Boolean> submit = pool.submit(() -> {
                gate.await();
                try { submissions.submit(owner, draft.requestId(), 0, revisor, "edt06-race"); return true; }
                catch (DraftException ex) { assertEquals(409, ex.getStatus().value()); return false; }
            });
            Future<Boolean> edit = pool.submit(() -> {
                gate.await();
                try
                {
                    drafts.save(owner, village, json.readValue("{\"requestId\":\"" + draft.requestId() +
                            "\",\"expectedVersion\":0,\"changes\":[]}", SaveVillageDraftRequest.class), "edt06-race");
                    return true;
                }
                catch (DraftException ex) { assertEquals(409, ex.getStatus().value()); return false; }
            });
            gate.countDown();
            assertTrue(submit.get(30, TimeUnit.SECONDS) ^ edit.get(30, TimeUnit.SECONDS));
        }
        finally { pool.shutdownNow(); }
        assertEquals(1L, jdbc.queryForObject("select version from village_content_requests where id=?", Long.class, draft.requestId()));
    }
}
