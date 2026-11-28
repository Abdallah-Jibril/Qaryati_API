package ps.qaryati.api.administration.staffuser.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class StaffAccountStatusPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/users/{userId}/status";
    private static final String STATUS_PATH = "$.status";
    private static final String ERROR_CODE_PATH = "$.errorCode";
    private static final String SUSPEND_BODY = "{\"status\":\"SUSPENDED\"}";
    private static final String CORRELATION_ID = "staff-status-test";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;

    private MockMvc mvc;
    private UUID adminId;
    private String adminToken;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .addFilters(context.getBean(CorrelationIdFilter.class))
                .build();
        adminId = createStaff(StaffRole.ADMIN);
        adminToken = bearerToken(adminId);
    }

    @Test
    void changesStatusRevokesOldSessionsAndAuditsEachActualChange() throws Exception
    {
        UUID userId = createStaff(StaffRole.EDITOR);
        String originalToken = bearerToken(userId);

        update(userId, SUSPEND_BODY)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath(STATUS_PATH).value("SUSPENDED"))
                .andExpect(jsonPath("$.returnedWorkCount").value(0))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/admin/users/" + userId))
                .andExpect(jsonPath("$._links.staffUsers.method").value("GET"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        update(userId, SUSPEND_BODY).andExpect(status().isOk());
        assertEquals(1L, staffUser(userId).getTokenVersion());
        assertEquals(1, auditCount(userId));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE actor_user_id = ? AND subject_user_id = ?
                  AND actor_role = 'ADMIN' AND action = 'STAFF_STATUS_CHANGED'
                  AND entity_type = 'STAFF_USER' AND entity_id = ?
                  AND correlation_id = ?
                  AND before_data ->> 'status' = 'ACTIVE'
                  AND after_data ->> 'status' = 'SUSPENDED'
                """, Integer.class, adminId, userId, userId, CORRELATION_ID));

        update(userId, "{\"status\":\"ACTIVE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath(STATUS_PATH).value("ACTIVE"));
        assertEquals(AccountStatus.ACTIVE, staffUser(userId).getAccountStatus());
        assertEquals(2L, staffUser(userId).getTokenVersion());
        assertEquals(2, auditCount(userId));

        mvc.perform(patch(ENDPOINT, userId).header(HttpHeaders.AUTHORIZATION, originalToken)
                        .contentType(MediaType.APPLICATION_JSON).content(SUSPEND_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disablesARevisor() throws Exception
    {
        UUID revisorId = createStaff(StaffRole.REVISOR);
        update(revisorId, "{\"status\":\"DISABLED\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath(STATUS_PATH).value("DISABLED"))
                .andExpect(jsonPath("$.returnedWorkCount").doesNotExist());
        assertEquals(AccountStatus.DISABLED, staffUser(revisorId).getAccountStatus());
    }

    @Test
    void requiresAnAdministratorToken() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        mvc.perform(patch(ENDPOINT, editorId).contentType(MediaType.APPLICATION_JSON).content(SUSPEND_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-AUTH-004"));
        mvc.perform(patch(ENDPOINT, editorId).header(HttpHeaders.AUTHORIZATION, bearerToken(editorId))
                        .contentType(MediaType.APPLICATION_JSON).content(SUSPEND_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-AUTH-005"));
    }

    @Test
    void protectsAdministratorAccounts() throws Exception
    {
        UUID otherAdmin = createStaff(StaffRole.ADMIN);
        update(otherAdmin, SUSPEND_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-ADMIN-003"));
        assertEquals(AccountStatus.ACTIVE, staffUser(otherAdmin).getAccountStatus());
        assertEquals(0, auditCount(otherAdmin));
    }

    @Test
    void returnsNotFoundForAnUnknownUser() throws Exception
    {
        update(UUID.randomUUID(), SUSPEND_BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-ADMIN-001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"status\":\"LOCKED\"}", "{\"status\":1}", "{"})
    void rejectsInvalidBodies(String body) throws Exception
    {
        update(adminId, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-VAL-001"));
    }

    @Test
    void rejectsInvalidUserIds() throws Exception
    {
        mvc.perform(patch(ENDPOINT, "not-a-uuid").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(SUSPEND_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The provided user ID is not a valid UUID."));
    }

    @Test
    void rejectsUnsupportedContentTypes() throws Exception
    {
        mvc.perform(patch(ENDPOINT, adminId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN).content(SUSPEND_BODY))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath(ERROR_CODE_PATH).value("QRY-VAL-001"));
    }

    private ResultActions update(UUID userId, String body) throws Exception
    {
        return mvc.perform(patch(ENDPOINT, userId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, role)
                VALUES (?, ?, 'Status Test User', ?, 'unused-test-hash', ?)
                """, id, id, id + "@example.test", role.name());
        return id;
    }

    private int auditCount(UUID id)
    {
        return jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE subject_user_id = ? AND action = 'STAFF_STATUS_CHANGED'",
                Integer.class, id
        );
    }

    private StaffUser staffUser(UUID id)
    {
        return staffUsers.findById(id).orElseThrow();
    }

    private String bearerToken(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUser(id));
    }
}
