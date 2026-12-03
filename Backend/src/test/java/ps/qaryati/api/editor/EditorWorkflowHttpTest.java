package ps.qaryati.api.editor;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ps.qaryati.api.editor.villagedraft.api.dto.SaveVillageDraftRequest;
import ps.qaryati.api.editor.villagedraft.application.VillageDraftService;
import ps.qaryati.api.editor.villagedraft.application.VillageSubmissionService;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the deployed HTTP/security path against a disposable PostgreSQL database. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jpa.hibernate.ddl-auto=validate")
@Testcontainers
class EditorWorkflowHttpTest
{
    @Container static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("editor_http_isolated").withUsername("editor_http_test")
            .withPassword("editor_http_test");

    @DynamicPropertySource static void datasource(DynamicPropertyRegistry registry)
    {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("JWT_SECRET", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("PASSWORD_SETUP_ENCRYPTION_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }

    @LocalServerPort int port;
    @MockitoBean PasswordSetupEmailSender emailSender;
    @Autowired JdbcTemplate jdbc;
    @Autowired StaffUserRepository staff;
    @Autowired JwtTokenService tokens;
    @Autowired VillageDraftService drafts;
    @Autowired VillageSubmissionService submissions;
    @Autowired ObjectMapper json;

    @Test void feedbackAndWithdrawalUseRealHttpAndEnforceOwnerRoleAndVersion() throws Exception
    {
        UUID editor = staff("EDITOR");
        UUID anotherEditor = staff("EDITOR");
        UUID revisor = staff("REVISOR");
        UUID village = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        UUID governorate = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) "
                + "values (?,?,'Published Arabic','Published English','PUBLISHED')", village, governorate);
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
        String change = "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village
                + "\",\"fieldName\":\"englishName\",\"newValue\":\"Proposal\",\"citations\":[{\"sourceId\":\""
                + source + "\"}]}";
        var draft = drafts.save(editor, village, json.readValue("{\"changes\":[" + change + "]}",
                SaveVillageDraftRequest.class), "http-test").draft();
        var submitted = submissions.submit(editor, draft.requestId(), draft.version(), revisor, "http-test");
        String path = "/api/v1/editor/submissions/" + draft.requestId();
        String editorToken = token(editor);

        String listPath = "/api/v1/editor/submissions";
        var page = call("GET", listPath + "?page=0&size=1", editorToken, null);
        assertEquals(200, page.statusCode());
        var row = json.readTree(page.body()).path("content").get(0);
        assertEquals(draft.requestId().toString(), row.path("submissionId").asText());
        assertEquals(path + "/review", row.path("_links").path("review").path("href").asText());
        assertEquals(0, json.readTree(call("GET", listPath, token(anotherEditor), null).body())
                .path("totalElements").asInt());
        assertEquals(403, call("GET", listPath, token(revisor), null).statusCode());
        assertEquals(400, call("GET", listPath + "?size=101", editorToken, null).statusCode());

        var feedback = call("GET", path + "/review", editorToken, null);
        assertEquals(200, feedback.statusCode());
        var body = json.readTree(feedback.body());
        assertEquals("PENDING_REVIEW", body.get("status").asText());
        assertEquals(1, body.get("currentReviewCycle").asInt());
        assertEquals("POST", body.path("_links").path("withdraw").path("method").asText());
        assertEquals(404, call("GET", path + "/review", token(anotherEditor), null).statusCode());
        assertEquals(403, call("GET", path + "/review", token(revisor), null).statusCode());

        String reason = "Correct source context";
        String withdrawal = "{\"reason\":\"" + reason + "\",\"expectedVersion\":"
                + submitted.version() + "}";
        var result = call("POST", path + "/withdraw", editorToken, withdrawal);
        assertEquals(200, result.statusCode());
        assertEquals("DRAFT", json.readTree(result.body()).path("status").asText());
        assertEquals(409, call("POST", path + "/withdraw", editorToken, withdrawal).statusCode());
        assertEquals("WITHDRAWN", jdbc.queryForObject(
                "select status from review_cycles where request_id=? and cycle_number=1", String.class,
                draft.requestId()));
        assertEquals(1L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? "
                + "and action='CONTENT_REQUEST_WITHDRAWN'", Long.class, draft.requestId()));
        var after = json.readTree(call("GET", path + "/review", editorToken, null).body());
        assertEquals("WITHDRAWN", after.path("reviewCycles").get(0).path("status").asText());
        assertTrue(after.path("_links").has("draft"));
        assertFalse(after.path("_links").has("withdraw"));
    }

    @Test void rejectedCorrectionAndResubmissionUseRealHttpAndPreserveAssessmentHistory() throws Exception
    {
        UUID editor = staff("EDITOR");
        UUID otherEditor = staff("EDITOR");
        UUID revisor = staff("REVISOR");
        UUID village = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        UUID governorate = UUID.randomUUID();
        jdbc.update("insert into governorates(id,arabic_name,english_name,code) values (?,?,?,?)",
                governorate, "G" + governorate, "G" + governorate,
                governorate.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        jdbc.update("insert into villages(id,governorate_id,arabic_name,english_name,status) "
                + "values (?,?,'Published Arabic','Published English','PUBLISHED')", village, governorate);
        jdbc.update("insert into sources(id,type,title,authority_type) values (?,'BOOK','Source','UNKNOWN')", source);
        var draft = drafts.save(editor, village, json.readValue("{\"changes\":[" + change(village, source, "First Proposal")
                + "]}", SaveVillageDraftRequest.class), "edt08-http").draft();
        UUID requestId = draft.requestId();
        UUID citationId = draft.changes().getFirst().citations().getFirst().citationId();
        submissions.submit(editor, requestId, draft.version(), revisor, "edt08-http");
        UUID firstCycle = jdbc.queryForObject("select id from review_cycles where request_id=? and cycle_number=1",
                UUID.class, requestId);
        String originalSnapshot = jdbc.queryForObject("select content_snapshot::text from review_cycles where id=?",
                String.class, firstCycle);
        String editorToken = token(editor);
        String revisorToken = token(revisor);
        String path = "/api/v1/editor/submissions/" + requestId;
        String assessment = "{\"evidenceStatus\":\"REJECTED\",\"assessmentNote\":\"Wrong page\"}";
        assertEquals(200, call("PUT", "/api/v1/revisor/source-citations/" + citationId + "/assessment",
                revisorToken, assessment).statusCode());
        String rejection = "{\"reviewCycleId\":\"" + firstCycle
                + "\",\"reviewComment\":\"Correct the citation\"}";
        assertEquals(200, call("PATCH", "/api/v1/revisor/review-requests/" + requestId + "/reject",
                revisorToken, rejection).statusCode());
        var rejectedFeedback = json.readTree(call("GET", path + "/review", editorToken, null).body());
        assertEquals("REJECTED", rejectedFeedback.path("status").asText());
        assertEquals("Correct the citation", rejectedFeedback.path("reviewCycles").get(0)
                .path("reviewComment").asText());
        assertEquals("Wrong page", rejectedFeedback.path("reviewCycles").get(0)
                .path("citationAssessments").get(0).path("assessmentNote").asText());
        assertTrue(rejectedFeedback.path("_links").has("correct"));
        long rejectedVersion = version(requestId);
        String correction = "{\"requestId\":\"" + requestId + "\",\"expectedVersion\":"
                + rejectedVersion + ",\"changes\":[" + change(village, source, "Corrected Proposal") + "]}";
        String correctionPath = "/api/v1/editor/villages/" + village;
        assertEquals(404, call("PATCH", correctionPath, token(otherEditor), correction).statusCode());
        assertEquals(403, call("PATCH", correctionPath, revisorToken, correction).statusCode());
        var corrected = call("PATCH", correctionPath, editorToken, correction);
        assertEquals(200, corrected.statusCode(), corrected.body());
        long correctedVersion = version(requestId);
        assertEquals(rejectedVersion + 1, correctedVersion);
        var correctedLinks = json.readTree(corrected.body()).path("_links");
        assertEquals(path + "/resubmit", correctedLinks.path("resubmit").path("href").asText());
        assertEquals("POST", correctedLinks.path("resubmit").path("method").asText());
        assertTrue(correctedLinks.has("review"));
        assertTrue(correctedLinks.has("revisors"));
        String resubmit = "{\"expectedVersion\":" + correctedVersion + ",\"revisorId\":\"" + revisor + "\"}";
        assertEquals(404, call("POST", path + "/resubmit", token(otherEditor), resubmit).statusCode());
        assertEquals(403, call("POST", path + "/resubmit", revisorToken, resubmit).statusCode());
        assertEquals(409, call("POST", path + "/resubmit", editorToken,
                "{\"expectedVersion\":" + rejectedVersion + ",\"revisorId\":\"" + revisor + "\"}").statusCode());
        var result = call("POST", path + "/resubmit", editorToken, resubmit);
        assertEquals(200, result.statusCode(), result.body());
        var submitted = json.readTree(result.body());
        assertEquals(requestId.toString(), submitted.path("submissionId").asText());
        assertEquals("PENDING_REVIEW", submitted.path("status").asText());
        assertEquals(2, submitted.path("revision").asInt());
        assertEquals(correctedVersion + 1, submitted.path("version").asLong());
        assertTrue(submitted.path("_links").has("review"));
        assertEquals(409, call("POST", path + "/resubmit", editorToken, resubmit).statusCode());
        assertResubmissionHistory(path, editorToken, requestId, firstCycle, citationId, originalSnapshot, village);
    }

    private void assertResubmissionHistory(String path, String editorToken, UUID requestId, UUID firstCycle,
                                           UUID citationId, String originalSnapshot, UUID village) throws Exception
    {
        var feedback = json.readTree(call("GET", path + "/review", editorToken, null).body());
        assertEquals(2, feedback.path("reviewCycles").size());
        assertEquals("IN_REVIEW", feedback.path("reviewCycles").get(0).path("status").asText());
        assertEquals("REJECTED", feedback.path("reviewCycles").get(1).path("status").asText());
        assertEquals("Wrong page", feedback.path("reviewCycles").get(1)
                .path("citationAssessments").get(0).path("assessmentNote").asText());
        assertEquals(originalSnapshot, jdbc.queryForObject("select content_snapshot::text from review_cycles where id=?",
                String.class, firstCycle));
        assertEquals(1L, jdbc.queryForObject("select count(*) from review_cycle_citation_assessments "
                + "where review_cycle_id=? and citation_id=? and evidence_status='REJECTED'", Long.class,
                firstCycle, citationId));
        assertEquals("PENDING", jdbc.queryForObject("select evidence_status from source_citations where id=?",
                String.class, citationId));
        assertEquals(2L, jdbc.queryForObject("select count(*) from audit_logs where request_id=? "
                + "and action='CONTENT_REQUEST_SUBMITTED'", Long.class, requestId));
        assertEquals("Published English", jdbc.queryForObject("select english_name from villages where id=?",
                String.class, village));
    }

    private String change(UUID village, UUID source, String value)
    {
        return "{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village
                + "\",\"fieldName\":\"englishName\",\"newValue\":\"" + value
                + "\",\"citations\":[{\"sourceId\":\"" + source + "\"}]}";
    }

    private long version(UUID requestId)
    {
        return jdbc.queryForObject("select version from village_content_requests where id=?", Long.class, requestId);
    }

    private UUID staff(String role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("insert into staff_users(id,created_by_admin_id,full_name,email,password_hash,role) "
                + "values (?,?,'Staff',?,'unused',?)", id, id, id + "@example.test", role);
        return id;
    }

    private String token(UUID id)
    {
        return tokens.generateAccessToken(staff.findById(id).orElseThrow());
    }

    private HttpResponse<String> call(String method, String path, String token, String body) throws Exception
    {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json");
        if (body == null) request.GET();
        else request.method(method, HttpRequest.BodyPublishers.ofString(body));
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
