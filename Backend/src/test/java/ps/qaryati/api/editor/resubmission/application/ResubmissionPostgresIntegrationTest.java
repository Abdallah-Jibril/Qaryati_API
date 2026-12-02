package ps.qaryati.api.editor.resubmission.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ps.qaryati.api.editor.villagedraft.api.dto.SaveVillageDraftRequest;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.editor.villagedraft.application.VillageDraftService;
import ps.qaryati.api.editor.villagedraft.application.VillageSubmissionService;
import ps.qaryati.api.revisor.reviewrequest.api.dto.RejectReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewRejectionService;
import ps.qaryati.api.revisor.citationassessment.api.dto.AssessCitationRequest;
import ps.qaryati.api.revisor.citationassessment.application.CitationAssessmentCommandService;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import tools.jackson.databind.ObjectMapper;

import java.util.Locale;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** PostgreSQL workflow: reject, correct the same request, and create a new immutable cycle. */
@SpringBootTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class ResubmissionPostgresIntegrationTest
{
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("edt08_isolated").withUsername("edt08_test").withPassword("edt08_test");

    @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.sql.init.mode", () -> "never");
        registry.add("JWT_SECRET", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("PASSWORD_SETUP_ENCRYPTION_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }

    @MockitoBean PasswordSetupEmailSender emailSender;
    @Autowired VillageDraftService drafts;
    @Autowired VillageSubmissionService submissions;
    @Autowired ReviewRejectionService rejections;
    @Autowired CitationAssessmentCommandService assessments;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired WebApplicationContext webContext;

    private UUID editor;
    private UUID other;
    private UUID revisor;
    private UUID village;
    private UUID source;

    @BeforeEach void seed()
    {
        editor = staff("EDITOR");
        other = staff("EDITOR");
        revisor = staff("REVISOR");
        village = UUID.randomUUID();
        source = UUID.randomUUID();
        UUID governorate = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) "
                + "values (?,?,'Published Arabic','Published English','PUBLISHED')", village, governorate);
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
    }

    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) "
                + "values (?,?,'Staff',?,'unused',?)", id, id, id + "@example.test", role);
        return id;
    }

    private String change(String value)
    {
        return "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village
                + "\",\"fieldName\":\"englishName\",\"newValue\":\"" + value
                + "\",\"citations\":[{\"sourceId\":\"" + source + "\"}]}";
    }

    private SaveVillageDraftRequest saveBody(UUID requestId, long version, String value)
    {
        String prefix = requestId == null ? "" : "\"requestId\":\"" + requestId
                + "\",\"expectedVersion\":" + version + ",";
        return json.readValue("{" + prefix + "\"changes\":[" + change(value) + "]}",
                SaveVillageDraftRequest.class);
    }

    private UUID rejectedRequest()
    {
        var draft = drafts.save(editor, village, saveBody(null, 0, "First Proposal"), "edt08-test").draft();
        var submitted = submissions.submit(editor, draft.requestId(), draft.version(), revisor, "edt08-test");
        UUID cycleId = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, submitted.submissionId());
        rejections.reject(revisor, submitted.submissionId(),
                new RejectReviewRequest(cycleId, "Correct the village name"), "edt08-test");
        return submitted.submissionId();
    }

    private long version(UUID id)
    {
        return jdbc.queryForObject("select version from village_content_requests where id=?", Long.class, id);
    }

    private SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor editorToken()
    {
        return SecurityMockMvcRequestPostProcessors.jwt()
                .jwt(token -> token.subject(editor.toString()).claim("role", "EDITOR"))
                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"));
    }

    @Test void correctionPreservesFirstSnapshotAndCreatesSecondCycle() throws Exception
    {
        UUID id = rejectedRequest();
        String firstSnapshot = jdbc.queryForObject("select content_snapshot::text from review_cycles "
                + "where request_id=? and cycle_number=1", String.class, id);
        String firstHash = jdbc.queryForObject("select snapshot_hash from review_cycles "
                + "where request_id=? and cycle_number=1", String.class, id);
        long rejectedVersion = version(id);
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
        mvc.perform(get("/api/v1/editor/drafts/{id}", id).with(editorToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$._links.review.method").value("GET"))
                .andExpect(jsonPath("$._links.update.method").value("PATCH"))
                .andExpect(jsonPath("$._links.submit").doesNotExist());
        var corrected = drafts.save(editor, village, saveBody(id, rejectedVersion, "Corrected Proposal"),
                "edt08-test").draft();
        assertEquals(id, corrected.requestId());
        assertEquals("REJECTED", corrected.status());
        var result = submissions.resubmit(editor, id, corrected.version(), revisor, "edt08-test");

        assertEquals(id, result.submissionId());
        assertEquals("PENDING_REVIEW", result.status());
        assertEquals(2, result.revision());
        assertEquals(corrected.version() + 1, result.version());
        assertEquals(2L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, id));
        assertEquals("REJECTED", jdbc.queryForObject("select status from review_cycles "
                + "where request_id=? and cycle_number=1", String.class, id));
        assertEquals("IN_REVIEW", jdbc.queryForObject("select status from review_cycles "
                + "where request_id=? and cycle_number=2", String.class, id));
        assertEquals(firstSnapshot, jdbc.queryForObject("select content_snapshot::text from review_cycles "
                + "where request_id=? and cycle_number=1", String.class, id));
        assertNotEquals(firstHash, jdbc.queryForObject("select snapshot_hash from review_cycles "
                + "where request_id=? and cycle_number=2", String.class, id));
        assertEquals("Published English", jdbc.queryForObject("select english_name from villages where id=?",
                String.class, village));
        assertEquals(2L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? "
                + "and action='CONTENT_REQUEST_SUBMITTED'", Long.class, id));
        long submittedVersion = result.version();
        assertEquals(409, assertThrows(DraftException.class,
                () -> submissions.resubmit(editor, id, submittedVersion, revisor, "edt08-test"))
                .getStatus().value());
    }

    @Test void rejectsNoCorrectionStaleVersionAndAnotherOwnerWithoutWrites()
    {
        UUID id = rejectedRequest();
        long current = version(id);
        assertEquals(400, assertThrows(DraftException.class,
                () -> submissions.resubmit(editor, id, current, revisor, "edt08-test"))
                .getStatus().value());
        drafts.save(editor, village, saveBody(id, current, "Corrected Proposal"), "edt08-test");
        assertEquals(409, assertThrows(DraftException.class,
                () -> submissions.resubmit(editor, id, current, revisor, "edt08-test"))
                .getStatus().value());
        long correctedVersion = version(id);
        assertEquals(404, assertThrows(DraftException.class,
                () -> submissions.resubmit(other, id, correctedVersion, revisor, "edt08-test"))
                .getStatus().value());
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, id));
        assertEquals("REJECTED", jdbc.queryForObject("select status from village_content_requests where id=?",
                String.class, id));
    }

    @Test void concurrentResubmissionsCreateOnlyOneSecondCycle() throws Exception
    {
        UUID id = rejectedRequest();
        long current = version(id);
        var corrected = drafts.save(editor, village, saveBody(id, current, "Corrected Proposal"),
                "edt08-race").draft();
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        try
        {
            List<Future<Boolean>> outcomes = new ArrayList<>();
            for (int i = 0; i < 2; i++)
                outcomes.add(workers.submit(() -> {
                    gate.await();
                    try
                    {
                        submissions.resubmit(editor, id, corrected.version(), revisor, "edt08-race");
                        return true;
                    }
                    catch (DraftException failure)
                    {
                        assertEquals(409, failure.getStatus().value());
                        return false;
                    }
                }));
            gate.countDown();
            int successes = 0;
            for (Future<Boolean> outcome : outcomes)
                if (outcome.get(30, TimeUnit.SECONDS)) successes++;
            assertEquals(1, successes);
        }
        finally { workers.shutdownNow(); }
        assertEquals(2L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, id));
        assertEquals(2, jdbc.queryForObject("select current_review_cycle from village_content_requests where id=?",
                Integer.class, id));
    }

    @Test void rejectsMissingPreviousReviewCycleWithoutNewWrites()
    {
        UUID id = rejectedRequest();
        long current = version(id);
        var corrected = drafts.save(editor, village, saveBody(id, current, "Corrected Proposal"),
                "edt08-history").draft();
        jdbc.update("delete from review_cycles where request_id=?", id);

        long correctedVersion = corrected.version();
        DraftException failure = assertThrows(DraftException.class,
                () -> submissions.resubmit(editor, id, correctedVersion, revisor, "edt08-history"));
        assertEquals(409, failure.getStatus().value());
        assertEquals(0L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?",
                Long.class, id));
        assertEquals("REJECTED", jdbc.queryForObject(
                "select status from village_content_requests where id=?", String.class, id));
    }

    @Test void assessedCitationRemainsUntouchedUntilHistoryCanBePreserved()
    {
        UUID id = rejectedRequest();
        UUID citation = jdbc.queryForObject("select sc.id from source_citations sc "
                + "join content_changes cc on cc.id=sc.content_change_id where cc.request_id=?",
                UUID.class, id);
        jdbc.update("update source_citations set evidence_status='REJECTED', assessed_by=?, "
                + "assessment_note='Original source is unreliable', assessed_at=now() where id=?",
                revisor, citation);
        long current = version(id);
        SaveVillageDraftRequest correction = saveBody(id, current, "Corrected Proposal");
        DraftException correctionError = assertThrows(DraftException.class,
                () -> drafts.save(editor, village, correction, "edt08-test"));
        assertEquals(409, correctionError.getStatus().value());
        assertEquals("QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION", correctionError.getCode());
        DraftException resubmitError = assertThrows(DraftException.class,
                () -> submissions.resubmit(editor, id, current, revisor, "edt08-test"));
        assertEquals(409, resubmitError.getStatus().value());
        assertEquals("Original source is unreliable", jdbc.queryForObject(
                "select assessment_note from source_citations where id=?", String.class, citation));
        assertEquals("REJECTED", jdbc.queryForObject(
                "select evidence_status from source_citations where id=?", String.class, citation));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, id));
        assertEquals(current, version(id));
    }

    @Test void assessedCitationHistorySurvivesCorrectionAndCanBeReassessedInNextCycle()
    {
        var draft = drafts.save(editor, village, saveBody(null, 0, "First Proposal"), "edt08-assessed").draft();
        UUID id = draft.requestId();
        UUID citation = draft.changes().getFirst().citations().getFirst().citationId();
        submissions.submit(editor, id, draft.version(), revisor, "edt08-assessed");
        UUID firstCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, id);
        assessments.assess(revisor, citation,
                new AssessCitationRequest(EvidenceStatus.REJECTED, "Original source is unreliable"),
                "edt08-assessed");
        rejections.reject(revisor, id, new RejectReviewRequest(firstCycle, "Correct the source"),
                "edt08-assessed");

        long rejectedVersion = version(id);
        var corrected = drafts.save(editor, village,
                saveBody(id, rejectedVersion, "Corrected Proposal"), "edt08-assessed").draft();
        var result = submissions.resubmit(editor, id, corrected.version(), revisor, "edt08-assessed");
        assertEquals(2, result.revision());
        assertEquals("PENDING_REVIEW", result.status());
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycle_citation_assessments "
                + "where review_cycle_id=? and citation_id=? and evidence_status='REJECTED' "
                + "and assessment_note='Original source is unreliable' and assessed_by=?",
                Long.class, firstCycle, citation, revisor));
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "select assessment_history_complete from review_cycles where id=?", Boolean.class, firstCycle));
        assertEquals("PENDING", jdbc.queryForObject(
                "select evidence_status from source_citations where id=?", String.class, citation));
        assertNull(jdbc.queryForObject("select assessment_note from source_citations where id=?",
                String.class, citation));
        assessments.assess(revisor, citation,
                new AssessCitationRequest(EvidenceStatus.ACCEPTED, "New source verified"),
                "edt08-assessed");
        UUID secondCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=2",
                UUID.class, id);
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycle_citation_assessments "
                + "where review_cycle_id=? and citation_id=? and evidence_status='ACCEPTED'",
                Long.class, secondCycle, citation));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycle_citation_assessments "
                + "where review_cycle_id=? and citation_id=? and evidence_status='REJECTED'",
                Long.class, firstCycle, citation));
    }

    @Test void assignedNewVillageUsesSameRejectedRequestAndDoesNotPublish() throws Exception
    {
        UUID draftVillage = UUID.randomUUID();
        UUID governorate = jdbc.queryForObject("select governorate_id from villages where id=?", UUID.class, village);
        village = draftVillage;
        UUID id = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) "
                + "values (?,?,'Unpublished Arabic','Unpublished English','DRAFT')", village, governorate);
        jdbc.update("insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,"
                + "type,status,title) values (?,?,?,?,'NEW_VILLAGE','DRAFT','Assigned village')",
                id, village, other, editor);
        var first = drafts.saveAssignedNewVillage(editor, id, saveBody(id, 0, "First Proposal"), "edt08-test");
        submissions.submitAssignedNewVillage(editor, id, first.version(), revisor, "edt08-test");
        UUID firstCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, id);
        rejections.reject(revisor, id, new RejectReviewRequest(firstCycle, "Correct assigned village"), "edt08-test");
        var mvc = MockMvcBuilders.webAppContextSetup(webContext).apply(springSecurity()).build();
        mvc.perform(get("/api/v1/editor/new-village-assignments").with(editorToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].requestId").value(id.toString()))
                .andExpect(jsonPath("$.content[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.content[0]._links.review.method").value("GET"));
        mvc.perform(get("/api/v1/editor/new-village-assignments")
                        .with(SecurityMockMvcRequestPostProcessors.jwt()
                                .jwt(token -> token.subject(other.toString()).claim("role", "EDITOR"))
                                .authorities(new SimpleGrantedAuthority("ROLE_EDITOR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/v1/editor/new-village-assignments/{id}", id).with(editorToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$._links.review.method").value("GET"))
                .andExpect(jsonPath("$._links.update.method").value("PATCH"))
                .andExpect(jsonPath("$._links.submit").doesNotExist());
        String firstHash = jdbc.queryForObject("select snapshot_hash from review_cycles where id=?",
                String.class, firstCycle);
        var corrected = drafts.saveAssignedNewVillage(editor, id,
                saveBody(id, version(id), "Corrected Proposal"), "edt08-test");
        var result = submissions.resubmit(editor, id, corrected.version(), revisor, "edt08-test");
        assertEquals(id, result.submissionId());
        assertEquals(2, result.revision());
        assertEquals("PENDING_REVIEW", result.status());
        assertEquals("DRAFT", jdbc.queryForObject("select status from villages where id=?", String.class, village));
        assertEquals("Unpublished English", jdbc.queryForObject("select english_name from villages where id=?",
                String.class, village));
        assertEquals(firstHash, jdbc.queryForObject("select snapshot_hash from review_cycles where id=?",
                String.class, firstCycle));
        assertEquals(2L, jdbc.queryForObject("select count(*) from review_cycles where request_id=?", Long.class, id));
    }

    @Test void assessedNewVillageCitationKeepsFirstCycleFeedbackAfterResubmission()
    {
        UUID governorate = jdbc.queryForObject("select governorate_id from villages where id=?", UUID.class, village);
        village = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) "
                + "values (?,?,'Unpublished Arabic','Unpublished English','DRAFT')", village, governorate);
        jdbc.update("insert into village_content_requests(id,village_id,created_by_staff_id,assigned_editor_id,"
                + "type,status,title) values (?,?,?,?,'NEW_VILLAGE','DRAFT','Assigned village')",
                id, village, other, editor);
        var first = drafts.saveAssignedNewVillage(editor, id, saveBody(id, 0, "First Proposal"), "edt08-new-assessed");
        UUID citation = first.changes().getFirst().citations().getFirst().citationId();
        submissions.submitAssignedNewVillage(editor, id, first.version(), revisor, "edt08-new-assessed");
        UUID firstCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, id);
        assessments.assess(revisor, citation,
                new AssessCitationRequest(EvidenceStatus.REJECTED, "Initial evidence is insufficient"),
                "edt08-new-assessed");
        rejections.reject(revisor, id, new RejectReviewRequest(firstCycle, "Correct assignment"),
                "edt08-new-assessed");
        var corrected = drafts.saveAssignedNewVillage(editor, id,
                saveBody(id, version(id), "Corrected Proposal"), "edt08-new-assessed");
        var result = submissions.resubmit(editor, id, corrected.version(), revisor, "edt08-new-assessed");
        assertEquals(id, result.submissionId());
        assertEquals(2, result.revision());
        assertEquals("PENDING_REVIEW", result.status());
        assertEquals("DRAFT", jdbc.queryForObject("select status from villages where id=?", String.class, village));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycle_citation_assessments "
                + "where review_cycle_id=? and citation_id=? and evidence_status='REJECTED' "
                + "and assessment_note='Initial evidence is insufficient'",
                Long.class, firstCycle, citation));
        assertEquals("PENDING", jdbc.queryForObject("select evidence_status from source_citations where id=?",
                String.class, citation));
    }
}
