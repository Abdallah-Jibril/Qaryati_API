package ps.qaryati.api.admin.dashboard.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Transactional
class AdminDashboardPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/dashboard";
    private static final String PENDING_SUGGESTIONS = "pendingNewVillageSuggestions";
    private static final String OPEN_ALERTS = "openSystemAlerts";
    private static final String ERROR_CODE = "$.errorCode";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;
    @Autowired private ObjectMapper json;

    private MockMvc mvc;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class))
                .build();
    }

    @Test
    void countsOnlyPendingNewVillagesAndOpenAlertsAndLinksToTheirLists() throws Exception
    {
        UUID adminId = createStaff(StaffRole.ADMIN);
        String token = bearerToken(adminId);
        JsonNode before = dashboard(token);
        createSuggestions();
        createAlerts(createStaff(StaffRole.EDITOR), adminId);

        JsonNode dashboard = dashboard(token);
        long pending = before.required(PENDING_SUGGESTIONS).asLong() + 1;
        long open = before.required(OPEN_ALERTS).asLong() + 1;
        assertEquals(pending, dashboard.required(PENDING_SUGGESTIONS).asLong());
        assertEquals(open, dashboard.required(OPEN_ALERTS).asLong());
        assertEquals(before.required("publishedVillages").asLong(), dashboard.required("publishedVillages").asLong());
        assertEquals(before.required("activeStaff").asLong() + 1, dashboard.required("activeStaff").asLong());

        JsonNode links = dashboard.required("_links");
        JsonNode self = links.required("self");
        assertEquals(ENDPOINT, self.required("href").asString());
        assertEquals("GET", self.required("method").asString());
        assertListCount(token, links.required(PENDING_SUGGESTIONS),
                "/api/v1/admin/new-village-suggestions?status=SUBMITTED", pending);
        assertListCount(token, links.required(OPEN_ALERTS), "/api/v1/admin/alerts?status=OPEN", open);
    }

    @Test
    void requiresValidBearerAuthentication() throws Exception
    {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));

        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void requiresAdminRole(StaffRole role) throws Exception
    {
        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, bearerToken(createStaff(role))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    private JsonNode dashboard(String token) throws Exception
    {
        return json.readTree(mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn().getResponse().getContentAsString());
    }

    private void assertListCount(String token, JsonNode link, String expectedHref, long count) throws Exception
    {
        String href = link.required("href").asString();
        assertEquals(expectedHref, href);
        assertEquals("GET", link.required("method").asString());
        JsonNode page = json.readTree(mvc.perform(get(URI.create(href)).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        assertEquals(count, page.required("totalElements").asLong());
    }

    private void createSuggestions()
    {
        UUID governorateId = jdbc.queryForObject("SELECT id FROM governorates LIMIT 1", UUID.class);
        UUID villageId = jdbc.queryForObject("SELECT id FROM villages WHERE status = 'PUBLISHED' LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO visitor_suggestions(governorate_id, type, status, source_type, source_value,
                    suggested_arabic_name, suggested_english_name, reviewed_at, rejection_reason)
                SELECT ?, 'NEW_VILLAGE', status, 'DOCUMENT', 'Dashboard test source',
                    'قرية تجريبية', 'Dashboard Test Village',
                    CASE WHEN status <> 'SUBMITTED' THEN CURRENT_TIMESTAMP END,
                    CASE WHEN status = 'REJECTED' THEN 'Test rejection' END
                FROM (VALUES ('SUBMITTED'), ('ACCEPTED'), ('REJECTED')) AS suggestions(status)
                """, governorateId);
        jdbc.update("""
                INSERT INTO visitor_suggestions(village_id, type, source_type, source_value, field_name, proposed_value)
                VALUES (?, 'CORRECTION', 'DOCUMENT', 'Dashboard test source', 'englishName', 'Corrected name')
                """, villageId);
    }

    private void createAlerts(UUID editorId, UUID adminId)
    {
        jdbc.update("""
                INSERT INTO system_alerts(target_user_id, reviewed_by_admin_id, type, status, severity,
                    trigger_count, reviewed_at, closed_at, resolution_action)
                SELECT ?, ?, 'ACCOUNT_LOCKED', status, 'HIGH', 5,
                    CASE WHEN status <> 'OPEN' THEN CURRENT_TIMESTAMP END,
                    CASE WHEN status = 'CLOSED' THEN CURRENT_TIMESTAMP END,
                    CASE WHEN status = 'CLOSED' THEN 'NO_ACTION' END
                FROM (VALUES ('OPEN'), ('UNDER_REVIEW'), ('CLOSED')) AS alerts(status)
                """, editorId, adminId);
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Dashboard Test User', ?, 'unused-hash', true, ?)
                """, id, id, id + "@example.test", role.name());
        return id;
    }

    private String bearerToken(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
