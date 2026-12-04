package ps.qaryati.api.admin.villagesuggestion.api;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class NewVillageSuggestionsPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/new-village-suggestions";
    private static final String REVIEW = ENDPOINT + "/{suggestionId}/review";
    private static final String VISITOR_SUGGESTIONS = "/api/v1/contribution/visitor-suggestions";
    private static final String SUBMITTED = "SUBMITTED";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String FIRST_SUGGESTION_ID = "$.content[0].suggestionId";
    private static final String REJECT_BODY = "{\"decision\":\"REJECT\",\"note\":\"  Source could not be verified.  \"}";
    private static final String ARABIC_NAME = "قرية تجريبية";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;
    @Autowired private ObjectMapper json;

    private MockMvc mvc;
    private String adminToken;
    private UUID adminId;
    private UUID governorateId;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class))
                .build();
        adminId = createStaff(StaffRole.ADMIN);
        adminToken = bearerToken(adminId);
        governorateId = jdbc.queryForObject("SELECT id FROM governorates ORDER BY code LIMIT 1", UUID.class);
    }

    @Test
    void listsAnonymousNewVillageSubmissionsAndExcludesCorrections() throws Exception
    {
        String firstId = submitNewVillage("First proposed village");
        String secondId = submitNewVillage("Second proposed village");
        jdbc.update("UPDATE visitor_suggestions SET visitor_details=CAST(? AS jsonb), wikidata_evidence=CAST(? AS jsonb) WHERE id=?",
                "{\"elevationMeters\":701}",
                "{\"entityId\":\"Q2915285\",\"elevationMeters\":720}", UUID.fromString(secondId));
        entityManager.clear();
        UUID existingVillageId = jdbc.queryForObject(
                "SELECT id FROM villages WHERE status = 'PUBLISHED' LIMIT 1", UUID.class);
        String correctionId = submitCorrection(existingVillageId);
        mvc.perform(patch(REVIEW, correctionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(REJECT_BODY))
                .andExpect(status().isNotFound());

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath(FIRST_SUGGESTION_ID).value(secondId))
                .andExpect(jsonPath("$.content[0].status").value(SUBMITTED))
                .andExpect(jsonPath("$.content[0].governorateId").value(governorateId.toString()))
                .andExpect(jsonPath("$.content[0].suggestedEnglishName").value("Second proposed village"))
                .andExpect(jsonPath("$.content[0].sourceType").value("DOCUMENT"))
                .andExpect(jsonPath("$.content[0].visitorDetails.elevationMeters").value(701))
                .andExpect(jsonPath("$.content[0].wikidataEvidence.entityId").value("Q2915285"))
                .andExpect(jsonPath("$.content[0].wikidataEvidence.elevationMeters").value(720))
                .andExpect(jsonPath("$.content[0].sourceValue").value("Local history notes"))
                .andExpect(jsonPath("$.content[0].submittedAt").isString())
                .andExpect(jsonPath("$.content[0].rejectionReason").doesNotExist())
                .andExpect(jsonPath("$.content[0]._links.review.href").value(ENDPOINT + "/" + secondId + "/review"))
                .andExpect(jsonPath("$.content[0]._links.review.method").value("PATCH"))
                .andExpect(jsonPath("$._links.self.href").value(ENDPOINT + "?status=SUBMITTED&page=0&size=1"))
                .andExpect(jsonPath("$._links.next.href").value(ENDPOINT + "?status=SUBMITTED&page=1&size=1"))
                .andExpect(jsonPath("$._links.prev").doesNotExist());

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("status", SUBMITTED).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_SUGGESTION_ID).value(firstId))
                .andExpect(jsonPath("$.content[0].visitorDetails").doesNotExist())
                .andExpect(jsonPath("$.content[0].wikidataEvidence").doesNotExist())
                .andExpect(jsonPath("$._links.prev.href").value(ENDPOINT + "?status=SUBMITTED&page=0&size=1"))
                .andExpect(jsonPath("$._links.next").doesNotExist());

        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs WHERE suggestion_id = ?
                  AND action = 'SUGGESTION_SUBMITTED' AND actor_type = 'ANONYMOUS_VISITOR'
                """, Integer.class, UUID.fromString(secondId)));
    }

    @Test
    void filtersReviewedSuggestionsAndShowsTheInternalReason()
            throws Exception
    {
        String pendingId = submitNewVillage("Pending village");
        String rejectedId = submitNewVillage("Rejected village");
        jdbc.update("""
                UPDATE visitor_suggestions SET status = 'REJECTED', reviewed_at = CURRENT_TIMESTAMP,
                       rejection_reason = 'Duplicate suggestion' WHERE id = ?
                """, UUID.fromString(rejectedId));
        entityManager.clear();

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath(FIRST_SUGGESTION_ID).value(pendingId));

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken).param("status", "REJECTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath(FIRST_SUGGESTION_ID).value(rejectedId))
                .andExpect(jsonPath("$.content[0].rejectionReason").value("Duplicate suggestion"))
                .andExpect(jsonPath("$.content[0]._links.review").doesNotExist())
                .andExpect(jsonPath("$.content[0].reviewedAt").isString());

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken).param("status", "ACCEPTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$._links.self.href").value(ENDPOINT + "?status=ACCEPTED&page=0&size=20"));
    }

    @ParameterizedTest
    @CsvSource({"status, INVALID", "page, -1", "page, 10001", "page, invalid", "size, 0", "size, 101"})
    void rejectsInvalidFilters(String parameter, String value) throws Exception
    {
        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken).param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void requiresAdministratorAccess() throws Exception
    {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, bearerToken(StaffRole.EDITOR)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    @Test
    void rejectsASuggestionAndRecordsTheAdminDecision() throws Exception
    {
        String suggestionId = submitNewVillage("Rejected proposal");
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(REJECT_BODY))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.suggestionId").value(suggestionId))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Source could not be verified."))
                .andExpect(jsonPath("$.draftRequestId").doesNotExist())
                .andExpect(jsonPath("$._links.reviewedSuggestions.href").value(ENDPOINT + "?status=REJECTED"));
        entityManager.flush();
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs WHERE suggestion_id = ? AND actor_user_id = ?
                  AND action = 'SUGGESTION_REJECTED' AND actor_role = 'ADMIN'
                  AND after_data ->> 'rejectionReason' = 'Source could not be verified.'
                """, Integer.class, UUID.fromString(suggestionId), adminId));
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(REJECT_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-SUG-003"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void assignsOneLinkedDraftToAnActiveEditor(boolean includeNote) throws Exception
    {
        String suggestionId = submitNewVillage("Village awaiting research");
        UUID editorId = createStaff(StaffRole.EDITOR);
        String body = includeNote
                ? "{\"decision\":\"ASSIGN_TO_EDITOR\",\"editorId\":\"%s\",\"note\":\"Check the source\"}".formatted(editorId)
                : assignment(editorId);

        jdbc.execute("CREATE ROLE suggestion_assignment_runtime");
        jdbc.execute("""
                GRANT SELECT ON governorates, staff_users, visitor_suggestions, villages,
                    village_content_requests, audit_logs TO suggestion_assignment_runtime
                """);
        jdbc.execute("GRANT UPDATE ON staff_users, visitor_suggestions TO suggestion_assignment_runtime");
        jdbc.execute("GRANT INSERT ON villages, village_content_requests, audit_logs TO suggestion_assignment_runtime");
        jdbc.execute("SET LOCAL ROLE suggestion_assignment_runtime");
        String response = mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.assignedEditorId").value(editorId.toString()))
                .andExpect(jsonPath("$.reviewedAt").isString())
                .andExpect(jsonPath("$.rejectionReason").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        var ids = json.readTree(response);
        UUID draftId = UUID.fromString(ids.get("draftRequestId").asString());
        UUID villageId = UUID.fromString(ids.get("villageId").asString());
        entityManager.flush();
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM village_content_requests r JOIN villages v ON v.id = r.village_id
                WHERE r.id = ? AND v.id = ? AND r.origin_suggestion_id = ? AND r.created_by_staff_id = ?
                  AND r.assigned_editor_id = ? AND r.type = 'NEW_VILLAGE' AND r.status = 'DRAFT'
                  AND v.status = 'DRAFT' AND v.english_name = 'Village awaiting research'
                """, Integer.class, draftId, villageId, UUID.fromString(suggestionId), adminId, editorId));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs WHERE suggestion_id = ? AND request_id = ? AND actor_user_id = ?
                  AND subject_user_id = ? AND action = 'SUGGESTION_ACCEPTED'
                """, Integer.class, UUID.fromString(suggestionId), draftId, adminId, editorId));

        mvc.perform(get("/api/v1/geography/villages/{id}", villageId)).andExpect(status().isNotFound());
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsAnUnknownEditor() throws Exception
    {
        String suggestionId = submitNewVillage("Missing editor proposal");
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(assignment(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-SUG-002"));
    }

    @ParameterizedTest
    @CsvSource({"REVISOR, ACTIVE, false", "EDITOR, SUSPENDED, false", "EDITOR, ACTIVE, true"})
    void rejectsAnUnavailableAssignee(StaffRole role, String accountStatus, boolean locked) throws Exception
    {
        String suggestionId = submitNewVillage("Unavailable editor proposal");
        UUID editorId = createStaff(role);
        jdbc.update("""
                UPDATE staff_users SET account_status = ?, account_locked = ?,
                    locked_at = CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END WHERE id = ?
                """, accountStatus, locked, locked, editorId);
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(assignment(editorId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-SUG-004"));
    }

    @ParameterizedTest
    @CsvSource({"قرية تجريبية, Another name", "اسم آخر, EXISTING PROPOSAL"})
    void rejectsDuplicateVillageNamesWithinTheGovernorate(String arabicName, String englishName) throws Exception
    {
        jdbc.update("INSERT INTO villages(governorate_id, arabic_name, english_name) VALUES (?, ?, ?)",
                governorateId, arabicName, englishName);
        String suggestionId = submitNewVillage("Existing proposal");
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(assignment(createStaff(StaffRole.EDITOR))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-SUG-005"));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void preservesLongNamesOnTheSuggestion(boolean arabicNameTooLong) throws Exception
    {
        String arabicName = arabicNameTooLong ? "ق".repeat(51) : ARABIC_NAME;
        String englishName = arabicNameTooLong ? "Short village name" : "E".repeat(51);
        String suggestionId = submitNewVillage(arabicName, englishName);
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(assignment(createStaff(StaffRole.EDITOR))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-SUG-006"));
        assertEquals(SUBMITTED, jdbc.queryForObject("SELECT status FROM visitor_suggestions WHERE id = ?",
                String.class, UUID.fromString(suggestionId)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"decision\":\"INVALID\"}", "{\"decision\":\"ASSIGN_TO_EDITOR\"}",
            "{\"decision\":\"REJECT\"}", "{\"decision\":\"REJECT\",\"note\":\"   \"}",
            "{\"decision\":\"REJECT\",\"editorId\":\"1033bc50-0f76-43c7-99c7-06ce7e86d9ff\",\"note\":\"Duplicate\"}"})
    void validatesTheReviewDecision(String body) throws Exception
    {
        mvc.perform(patch(REVIEW, UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void requiresAdminAccessAndValidReviewRequestMediaType() throws Exception
    {
        UUID suggestionId = UUID.randomUUID();
        mvc.perform(patch(REVIEW, suggestionId).contentType(MediaType.APPLICATION_JSON).content(REJECT_BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, bearerToken(createStaff(StaffRole.REVISOR)))
                        .contentType(MediaType.APPLICATION_JSON).content(REJECT_BODY))
                .andExpect(status().isForbidden());
        mvc.perform(patch(REVIEW, "invalid").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(REJECT_BODY))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(REVIEW, suggestionId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN).content(REJECT_BODY))
                .andExpect(status().isUnsupportedMediaType());
    }

    private String assignment(UUID editorId)
    {
        return "{\"decision\":\"ASSIGN_TO_EDITOR\",\"editorId\":\"%s\"}".formatted(editorId);
    }

    private String submitNewVillage(String englishName) throws Exception
    {
        return submitNewVillage(ARABIC_NAME, englishName);
    }

    private String submitNewVillage(String arabicName, String englishName) throws Exception
    {
        String response = mvc.perform(post(VISITOR_SUGGESTIONS + "/new-village")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"governorateId":"%s","suggestedArabicName":"%s",
                                 "suggestedEnglishName":"%s","sourceType":"DOCUMENT","sourceValue":"Local history notes"}
                                """.formatted(governorateId, arabicName, englishName)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(SUBMITTED))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asString();
    }

    private String submitCorrection(UUID villageId) throws Exception
    {
        String response = mvc.perform(post(VISITOR_SUGGESTIONS + "/correction").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"villageId":"%s","fieldName":"englishName","proposedValue":"Corrected name",
                                 "sourceType":"DOCUMENT","sourceValue":"Reference document"}
                                """.formatted(villageId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asString();
    }

    private String bearerToken(StaffRole role)
    {
        return bearerToken(createStaff(role));
    }

    private String bearerToken(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Suggestion List Test User', ?, 'unused-hash', true, ?)
                """, id, id, id + "@example.test", role.name());
        return id;
    }
}
