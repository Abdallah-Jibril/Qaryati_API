package ps.qaryati.api.administration.villagesuggestion.api;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class NewVillageSuggestionsPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/new-village-suggestions";
    private static final String VISITOR_SUGGESTIONS = "/api/v1/contribution/visitor-suggestions";
    private static final String SUBMITTED = "SUBMITTED";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String FIRST_SUGGESTION_ID = "$.content[0].suggestionId";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;
    @Autowired private ObjectMapper json;

    private MockMvc mvc;
    private String adminToken;
    private UUID governorateId;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class))
                .build();
        adminToken = bearerToken(StaffRole.ADMIN);
        governorateId = jdbc.queryForObject("SELECT id FROM governorates ORDER BY code LIMIT 1", UUID.class);
    }

    @Test
    void listsAnonymousNewVillageSubmissionsAndExcludesCorrections() throws Exception
    {
        String firstId = submitNewVillage("First proposed village");
        String secondId = submitNewVillage("Second proposed village");
        UUID existingVillageId = jdbc.queryForObject(
                "SELECT id FROM villages WHERE status = 'PUBLISHED' LIMIT 1", UUID.class);
        mvc.perform(post(VISITOR_SUGGESTIONS + "/correction").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"villageId":"%s","fieldName":"englishName","proposedValue":"Corrected name",
                                 "sourceType":"DOCUMENT","sourceValue":"Reference document"}
                                """.formatted(existingVillageId)))
                .andExpect(status().isCreated());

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
                .andExpect(jsonPath("$.content[0].sourceValue").value("Local history notes"))
                .andExpect(jsonPath("$.content[0].submittedAt").isString())
                .andExpect(jsonPath("$.content[0].rejectionReason").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").value(ENDPOINT + "?status=SUBMITTED&page=0&size=1"))
                .andExpect(jsonPath("$._links.next.href").value(ENDPOINT + "?status=SUBMITTED&page=1&size=1"))
                .andExpect(jsonPath("$._links.prev").doesNotExist());

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("status", SUBMITTED).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(FIRST_SUGGESTION_ID).value(firstId))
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

    private String submitNewVillage(String englishName) throws Exception
    {
        String response = mvc.perform(post(VISITOR_SUGGESTIONS + "/new-village")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"governorateId":"%s","suggestedArabicName":"قرية تجريبية",
                                 "suggestedEnglishName":"%s","sourceType":"DOCUMENT","sourceValue":"Local history notes"}
                                """.formatted(governorateId, englishName)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(SUBMITTED))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asString();
    }

    private String bearerToken(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Suggestion List Test User', ?, 'unused-hash', true, ?)
                """, id, id, id + "@example.test", role.name());
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
