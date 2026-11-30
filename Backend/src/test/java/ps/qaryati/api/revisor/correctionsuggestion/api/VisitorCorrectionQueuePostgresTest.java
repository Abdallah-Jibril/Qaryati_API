package ps.qaryati.api.revisor.correctionsuggestion.api;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class VisitorCorrectionQueuePostgresTest extends PostgresIntegrationTest
{
    private static final String QUEUE = "/api/v1/revisor/visitor-correction-suggestions";
    private static final String SUBMISSIONS = "/api/v1/contribution/visitor-suggestions";
    private static final String VILLAGES = "/api/v1/geography/villages/";
    private static final String SOURCE = "https://example.org/village-reference";
    private static final String ITEM = "$.content[0]";
    private static final String REVISOR = "REVISOR";
    private static final String ENGLISH_NAME = "englishName";
    private static final String INITIAL_NAME = "Test village";
    private static final String UPDATED_NAME = "Updated village";
    private static final String ACCEPTED = "ACCEPTED";
    private static final String REJECTED = "REJECTED";
    private static final String APPROVE = "APPROVE";
    private static final String REJECT = "REJECT";
    private static final String REASON = "Source does not support the correction.";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String REVIEW_PATH = QUEUE + "/{id}/review";
    private static final String DECISION = "decision";
    private static final String BASELINE = "expectedCurrentValue";
    private static final String NOTE = "note";
    private static final String CURRENT_VALUE = "$.currentValue";
    private static final String ELEVATION = "elevationMeters";
    private static final String ELEVATION_BASELINE = "320.25";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entities;
    @Autowired private ObjectMapper json;

    private MockMvc mvc;
    private UUID village;
    private UUID governorate;
    private UUID reviewer;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        governorate = jdbc.queryForObject("select id from governorates order by code limit 1", UUID.class);
        village = UUID.randomUUID();
        jdbc.update("""
                insert into villages (id, governorate_id, arabic_name, english_name, status, elevation_meters)
                values (?, ?, 'قرية للاختبار', 'Test village', 'PUBLISHED', 320.25)
                """, village, governorate);
        reviewer = UUID.randomUUID();
        jdbc.update("""
                insert into staff_users (id, created_by_admin_id, full_name, email, password_hash, role)
                values (?, ?, 'Correction revisor', ?, 'unused', 'REVISOR')
                """, reviewer, reviewer, reviewer + "@example.test");
    }

    @Test
    void listsCorrectionsFromVisitorSubmissionsWithStablePaginationAndCurrentValues() throws Exception
    {
        var older = submitCorrection(ELEVATION, "325.50");
        var newer = submitCorrection(ENGLISH_NAME, UPDATED_NAME);
        jdbc.update("update visitor_suggestions set submitted_at = now() - interval '1 day' where id = ?", older);
        entities.clear();
        mvc.perform(post(SUBMISSIONS + "/new-village").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("governorateId", governorate,
                                "suggestedArabicName", "قرية مقترحة", "suggestedEnglishName", "Suggested village",
                                "sourceType", "URL", "sourceValue", SOURCE))))
                .andExpect(status().isCreated());

        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath(ITEM + ".suggestionId").value(newer.toString()))
                .andExpect(jsonPath(ITEM + ".fieldName").value(ENGLISH_NAME))
                .andExpect(jsonPath(ITEM + ".currentValue").value(INITIAL_NAME))
                .andExpect(jsonPath(ITEM + ".proposedValue").value(UPDATED_NAME))
                .andExpect(jsonPath(ITEM + ".sourceValue").value(SOURCE))
                .andExpect(jsonPath(ITEM + "._links.village.href").value(VILLAGES + village))
                .andExpect(jsonPath(ITEM + "._links.review.href").value(QUEUE + "/" + newer + "/review"))
                .andExpect(jsonPath(ITEM + "._links.review.method").value("PATCH"))
                .andExpect(jsonPath("$._links.next.href").value(QUEUE + "?status=SUBMITTED&page=1&size=1"));

        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ITEM + ".suggestionId").value(older.toString()))
                .andExpect(jsonPath(ITEM + ".currentValue").value(ELEVATION_BASELINE))
                .andExpect(jsonPath(ITEM + ".proposedValue").value("325.50"))
                .andExpect(jsonPath("$._links.prev.href").value(QUEUE + "?status=SUBMITTED&page=0&size=1"));
    }

    @Test
    void returnsReviewedCorrectionsAndOmitsPublicLinksForArchivedVillages() throws Exception
    {
        var id = submitCorrection("nameOrigin", "Suggested name origin");
        jdbc.update("update villages set status = 'ARCHIVED' where id = ?", village);
        jdbc.update("""
                update visitor_suggestions set status = 'REJECTED', reviewed_at = now(),
                rejection_reason = 'Source does not support the correction.' where id = ?
                """, id);
        entities.clear();

        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("status", REJECTED))
                .andExpect(status().isOk())
                .andExpect(jsonPath(ITEM + ".suggestionId").value(id.toString()))
                .andExpect(jsonPath(ITEM + ".villageStatus").value("ARCHIVED"))
                .andExpect(jsonPath(ITEM + ".currentValue").doesNotExist())
                .andExpect(jsonPath(ITEM + ".reviewedAt").isString())
                .andExpect(jsonPath(ITEM + ".rejectionReason").value(REASON))
                .andExpect(jsonPath(ITEM + "._links.review").doesNotExist())
                .andExpect(jsonPath(ITEM + "._links.village").doesNotExist());
        mvc.perform(get(QUEUE).with(staff(REVISOR)).param("status", ACCEPTED))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @ParameterizedTest
    @CsvSource({"status, UNKNOWN", "page, -1", "page, 10001", "page, invalid", "size, 0", "size, 101"})
    void validatesStatusAndPageBounds(String parameter, String value) throws Exception
    {
        mvc.perform(get(QUEUE).with(staff(REVISOR)).param(parameter, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void requiresTheRevisorRole() throws Exception
    {
        mvc.perform(get(QUEUE)).andExpect(status().isUnauthorized());
        mvc.perform(get(QUEUE).with(staff("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(get(QUEUE).with(staff("EDITOR"))).andExpect(status().isForbidden());
    }

    @Test
    void appliesTheVisitorProposalAndAuditsTheExactChange() throws Exception
    {
        var id = submitCorrection(ENGLISH_NAME, UPDATED_NAME);
        String publicDetails = VILLAGES + village;
        mvc.perform(get(publicDetails)).andExpect(status().isOk())
                .andExpect(jsonPath("$." + ENGLISH_NAME).value(INITIAL_NAME));
        var input = Map.of(DECISION, APPROVE, BASELINE, INITIAL_NAME);
        decide(id, input).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.status").value(ACCEPTED))
                .andExpect(jsonPath("$.reviewedBy").value(reviewer.toString()))
                .andExpect(jsonPath(CURRENT_VALUE).value(UPDATED_NAME))
                .andExpect(jsonPath("$._links.reviewedSuggestions.href").value(QUEUE + "?status=" + ACCEPTED))
                .andExpect(jsonPath("$._links.village.href").value(publicDetails));
        entities.flush();
        mvc.perform(get(publicDetails)).andExpect(status().isOk())
                .andExpect(jsonPath("$." + ENGLISH_NAME).value(UPDATED_NAME));

        assertEquals(UPDATED_NAME, englishName());
        var event = jdbc.queryForMap("""
                select action, actor_user_id, actor_role, village_id, before_data ->> 'currentValue' as previous,
                       after_data ->> 'currentValue' as current, after_data ->> 'sourceValue' as source
                from audit_logs where suggestion_id = ? and action = 'SUGGESTION_ACCEPTED'
                """, id);
        assertEquals("SUGGESTION_ACCEPTED", event.get("action"));
        assertEquals(reviewer, event.get("actor_user_id"));
        assertEquals(REVISOR, event.get("actor_role"));
        assertEquals(village, event.get("village_id"));
        assertEquals(INITIAL_NAME, event.get("previous"));
        assertEquals(UPDATED_NAME, event.get("current"));
        assertEquals(SOURCE, event.get("source"));

        decide(id, input).andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-COR-002"));
    }

    @Test
    void appliesNumericProposalsAndCanFillPreviouslyEmptyFields() throws Exception
    {
        var elevation = submitCorrection(ELEVATION, "325.50");
        decide(elevation, Map.of(DECISION, APPROVE, BASELINE, ELEVATION_BASELINE))
                .andExpect(status().isOk())
                .andExpect(jsonPath(CURRENT_VALUE).value("325.50"));

        var origin = submitCorrection("nameOrigin", "Documented origin");
        decide(origin, Map.of(DECISION, APPROVE)).andExpect(status().isOk())
                .andExpect(jsonPath(CURRENT_VALUE).value("Documented origin"));
    }

    @Test
    void rejectionRecordsTheReasonAndLeavesArchivedContentUnchanged() throws Exception
    {
        var id = submitCorrection(ENGLISH_NAME, UPDATED_NAME);
        archiveVillage();
        decide(id, Map.of(DECISION, REJECT, NOTE, " " + REASON + " "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(REJECTED))
                .andExpect(jsonPath("$.note").value(REASON))
                .andExpect(jsonPath("$._links.village").doesNotExist());
        entities.flush();

        assertEquals(INITIAL_NAME, englishName());
        assertEquals(REASON, jdbc.queryForObject("select rejection_reason from visitor_suggestions where id = ?",
                String.class, id));
        assertEquals(REASON, jdbc.queryForObject("""
                select after_data ->> 'note' from audit_logs where suggestion_id = ? and action = 'SUGGESTION_REJECTED'
                """, String.class, id));
    }

    @Test
    void detectsAChangeToTheValueWhileTheRevisorWasReading() throws Exception
    {
        var id = submitCorrection(ENGLISH_NAME, UPDATED_NAME);
        String changedName = "Already corrected village";
        jdbc.update("update villages set english_name = ? where id = ?", changedName, village);
        entities.clear();
        decide(id, Map.of(DECISION, APPROVE, BASELINE, INITIAL_NAME))
                .andExpect(status().isConflict()).andExpect(jsonPath(ERROR_CODE).value("QRY-COR-004"));
        assertEquals(changedName, englishName());
        assertEquals("SUBMITTED", jdbc.queryForObject("select status from visitor_suggestions where id = ?",
                String.class, id));
    }

    @Test
    void rejectsApprovalForArchivedVillages() throws Exception
    {
        var id = submitCorrection(ENGLISH_NAME, UPDATED_NAME);
        archiveVillage();
        decide(id, Map.of(DECISION, APPROVE, BASELINE, INITIAL_NAME))
                .andExpect(status().isConflict()).andExpect(jsonPath(ERROR_CODE).value("QRY-COR-003"));
    }

    @ParameterizedTest
    @CsvSource({"status, PUBLISHED, value", "elevationMeters, 320.25, invalid-number", "elevationMeters, 320.25, -100000"})
    void preventsInvalidStoredCorrections(String field, String baseline, String proposal) throws Exception
    {
        var id = submitCorrection(ENGLISH_NAME, UPDATED_NAME);
        entities.flush();
        jdbc.update("update visitor_suggestions set field_name = ?, proposed_value = ? where id = ?", field, proposal, id);
        entities.clear();
        decide(id, Map.of(DECISION, APPROVE, BASELINE, baseline))
                .andExpect(status().isConflict()).andExpect(jsonPath(ERROR_CODE).value("QRY-COR-005"));
    }

    @Test
    void returnsNotFoundForAnUnknownCorrection() throws Exception
    {
        decide(UUID.randomUUID(), Map.of(DECISION, REJECT, NOTE, REASON))
                .andExpect(status().isNotFound()).andExpect(jsonPath(ERROR_CODE).value("QRY-COR-001"));
    }

    @Test
    void validatesDecisionBodiesAndRequiresTheRevisorRole() throws Exception
    {
        var id = UUID.randomUUID();
        decide(id, Map.of()).andExpect(status().isBadRequest());
        decide(id, Map.of(DECISION, "UNKNOWN")).andExpect(status().isBadRequest());
        decide(id, Map.of(DECISION, REJECT)).andExpect(status().isBadRequest());
        decide(id, Map.of(DECISION, REJECT, NOTE, "  ")).andExpect(status().isBadRequest());
        decide(id, Map.of(DECISION, REJECT, NOTE, "a".repeat(501))).andExpect(status().isBadRequest());
        mvc.perform(patch(REVIEW_PATH, "invalid").with(staff(REVISOR))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(REVIEW_PATH, id).with(staff(REVISOR)).contentType(MediaType.TEXT_PLAIN))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(patch(REVIEW_PATH, id)).andExpect(status().isUnauthorized());
        mvc.perform(patch(REVIEW_PATH, id).with(staff("ADMIN"))).andExpect(status().isForbidden());
        mvc.perform(patch(REVIEW_PATH, id).with(staff("EDITOR"))).andExpect(status().isForbidden());
    }

    private ResultActions decide(UUID id, Map<String, String> input) throws Exception
    {
        var actor = staff(REVISOR).jwt(token -> token.subject(reviewer.toString()));
        return mvc.perform(patch(REVIEW_PATH, id).with(actor).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(input)));
    }

    private String englishName()
    {
        return jdbc.queryForObject("select english_name from villages where id = ?", String.class, village);
    }

    private void archiveVillage()
    {
        jdbc.update("update villages set status = 'ARCHIVED' where id = ?", village);
        entities.clear();
    }

    private UUID submitCorrection(String field, String proposed) throws Exception
    {
        var input = Map.of("villageId", village, "fieldName", field, "proposedValue", proposed,
                "sourceType", "URL", "sourceValue", SOURCE);
        var response = mvc.perform(post(SUBMISSIONS + "/correction").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(input)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        var body = json.readTree(response.getContentAsString());
        return UUID.fromString(body.get("id").asString());
    }

    private static JwtRequestPostProcessor staff(String role)
    {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
