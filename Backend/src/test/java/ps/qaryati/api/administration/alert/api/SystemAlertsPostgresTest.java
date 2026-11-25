package ps.qaryati.api.administration.alert.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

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
class SystemAlertsPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/alerts";
    private static final String STATUS_ENDPOINT = ENDPOINT + "/{alertId}/status";
    private static final String START_REVIEW = "{\"status\":\"UNDER_REVIEW\"}";
    private static final String CLOSE = """
            {"status":"CLOSED","resolutionAction":"NO_ACTION","resolutionNote":" Reviewed history. "}
            """;
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    private static final String EDITOR_THRESHOLD = "EDITOR_REJECTION_THRESHOLD";
    private static final String UNLOCK_LINK = "$.content[0]._links.unlock";
    private static final String UPDATE_STATUS_LINK = "$.content[0]._links.updateStatus";
    private static final String EMAIL_SUFFIX = "@example.test";
    private static final String CORRELATION_ID = "account-lock-alert-test";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;
    @Autowired private PasswordEncoder passwords;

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
    void recordsOneAlertAndSystemAuditOnTheFifthFailure() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        String request = """
                {"email":"%s","password":"wrong-password"}
                """.formatted(editorId + EMAIL_SUFFIX);
        for (int attempt = 1; attempt <= 6; attempt++)
        {
            mvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(request)
                            .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID))
                    .andExpect(status().is(attempt >= 5 ? 423 : 401));
        }
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE action = 'STAFF_ACCOUNT_LOCKED' AND actor_type = 'SYSTEM' AND actor_user_id IS NULL
                  AND subject_user_id = ? AND correlation_id = ?
                  AND before_data ->> 'locked' = 'false'
                  AND after_data ->> 'locked' = 'true' AND after_data ->> 'failedLoginAttempts' = '5'
                """, Integer.class, editorId, CORRELATION_ID));
        assertEquals(AccountStatus.ACTIVE, staffUsers.findById(editorId).orElseThrow().getAccountStatus());

        mvc.perform(get(ENDPOINT).param("type", ACCOUNT_LOCKED).param("status", "OPEN")
                        .param("userId", editorId.toString()).param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(editorId.toString()))
                .andExpect(jsonPath("$.content[0].count").value(5))
                .andExpect(jsonPath("$.content[0].severity").value("HIGH"))
                .andExpect(jsonPath("$.content[0]._links.staffUser.method").value("GET"))
                .andExpect(jsonPath(UPDATE_STATUS_LINK + ".method").value("PATCH"))
                .andExpect(jsonPath(UNLOCK_LINK + ".method").value("PATCH"));

        mvc.perform(patch("/api/v1/admin/users/{userId}/unlock", editorId)
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Identity verified\"}"))
                .andExpect(status().isOk());
        mvc.perform(get(ENDPOINT).param("userId", editorId.toString())
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath(UNLOCK_LINK).doesNotExist());
    }

    @Test
    void exposesOneEditorAlertWhenTheStoredCounterCrossesTen() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        UUID revisorId = createStaff(StaffRole.REVISOR);
        setRejections(editorId, 9);
        assertEquals(0, alertCount(editorId));

        setRejections(editorId, 10);
        setRejections(editorId, 11);
        setRejections(revisorId, 10);
        assertEquals(1, alertCount(editorId));
        assertEquals(0, alertCount(revisorId));
        assertEquals(AccountStatus.ACTIVE, staffUsers.findById(editorId).orElseThrow().getAccountStatus());

        mvc.perform(get(ENDPOINT).param("userId", editorId.toString()).param("type", EDITOR_THRESHOLD)
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value(EDITOR_THRESHOLD))
                .andExpect(jsonPath("$.content[0].count").value(10))
                .andExpect(jsonPath("$.content[0].severity").value("MEDIUM"))
                .andExpect(jsonPath(UNLOCK_LINK).doesNotExist());
    }

    @Test
    void paginatesAlertsAndOmitsActionsForClosedAlerts() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        setRejections(editorId, 10);
        jdbc.update("""
                UPDATE staff_users SET account_locked = true, locked_at = CURRENT_TIMESTAMP,
                                       failed_login_attempts = 5 WHERE id = ?
                """, editorId);
        jdbc.update("""
                INSERT INTO system_alerts(target_user_id, reviewed_by_admin_id, type, status, severity,
                                          trigger_count, reviewed_at, closed_at, resolution_action,
                                          created_at)
                VALUES (?, ?, 'ACCOUNT_LOCKED', 'CLOSED', 'HIGH', 5, now(), now(), 'NO_ACTION',
                        now() - interval '1 day')
                """, editorId, adminId);
        mvc.perform(get(ENDPOINT).param("userId", editorId.toString()).param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].type").value(EDITOR_THRESHOLD))
                .andExpect(jsonPath("$._links.next.href").value(
                        ENDPOINT + "?userId=" + editorId + "&page=1&size=1"))
                .andExpect(jsonPath("$._links.prev").doesNotExist());
        mvc.perform(get(ENDPOINT).param("userId", editorId.toString()).param("size", "1").param("page", "1")
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("CLOSED"))
                .andExpect(jsonPath(UPDATE_STATUS_LINK).doesNotExist())
                .andExpect(jsonPath(UNLOCK_LINK).doesNotExist())
                .andExpect(jsonPath("$._links.prev.href").value(
                        ENDPOINT + "?userId=" + editorId + "&page=0&size=1"))
                .andExpect(jsonPath("$._links.next").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"type=invalid", "status=invalid", "userId=invalid", "page=-1", "size=101"})
    void rejectsInvalidFilters(String filter) throws Exception
    {
        String[] fields = filter.split("=");
        mvc.perform(get(ENDPOINT).param(fields[0], fields[1]).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void requiresAdminAccess() throws Exception
    {
        mvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
        UUID revisorId = createStaff(StaffRole.REVISOR);
        mvc.perform(get(ENDPOINT).header(HttpHeaders.AUTHORIZATION, bearerToken(revisorId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    @Test
    void reviewsAndClosesAnAlertWithAnAuditEntryForEachTransition() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        UUID alertId = createEditorAlert(editorId);
        String updatePath = ENDPOINT + "/" + alertId + "/status";

        mvc.perform(patch(STATUS_ENDPOINT, alertId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(START_REVIEW))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.previousStatus").value("OPEN"))
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.reviewedByAdminId").value(adminId.toString()))
                .andExpect(jsonPath("$.reviewedAt").isString())
                .andExpect(jsonPath("$.closedAt").doesNotExist())
                .andExpect(jsonPath("$._links.updateStatus.href").value(updatePath));

        mvc.perform(patch(STATUS_ENDPOINT, alertId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(START_REVIEW))
                .andExpect(status().isConflict());

        mvc.perform(patch(STATUS_ENDPOINT, alertId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                        .contentType(MediaType.APPLICATION_JSON).content(CLOSE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alertId.toString()))
                .andExpect(jsonPath("$.userId").value(editorId.toString()))
                .andExpect(jsonPath("$.previousStatus").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isString())
                .andExpect(jsonPath("$.resolutionAction").value("NO_ACTION"))
                .andExpect(jsonPath("$.resolutionNote").value("Reviewed history."))
                .andExpect(jsonPath("$._links.updateStatus").doesNotExist())
                .andExpect(jsonPath("$._links.alerts.href").value(ENDPOINT + "?userId=" + editorId));

        mvc.perform(patch(STATUS_ENDPOINT, alertId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(START_REVIEW))
                .andExpect(status().isConflict());

        assertEquals(2, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE entity_type = 'SYSTEM_ALERT' AND entity_id = ? AND actor_user_id = ?
                  AND subject_user_id = ? AND correlation_id = ?
                  AND ((action = 'SYSTEM_ALERT_REVIEWED' AND before_data ->> 'status' = 'OPEN'
                        AND after_data ->> 'status' = 'UNDER_REVIEW')
                    OR (action = 'SYSTEM_ALERT_CLOSED' AND before_data ->> 'status' = 'UNDER_REVIEW'
                        AND after_data ->> 'status' = 'CLOSED' AND after_data ->> 'resolutionAction' = 'NO_ACTION'
                        AND after_data ->> 'resolutionNote' = 'Reviewed history.'))
                """, Integer.class, alertId, adminId, editorId, CORRELATION_ID));
        assertEquals(AccountStatus.ACTIVE, staffUsers.findById(editorId).orElseThrow().getAccountStatus());
    }

    @Test
    void rejectsMissingAlertsAndDisallowedTransitions()
            throws Exception
    {
        mvc.perform(patch(STATUS_ENDPOINT, UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(START_REVIEW))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ALERT-001"));
        UUID alertId = createEditorAlert(createStaff(StaffRole.EDITOR));
        mvc.perform(patch(STATUS_ENDPOINT, alertId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(CLOSE))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ALERT-002"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", "{\"status\":\"INVALID\"}", "{\"status\":\"CLOSED\"}",
            "{\"status\":\"CLOSED\",\"resolutionAction\":\"NO_ACTION\"}",
            "{\"status\":\"CLOSED\",\"resolutionAction\":\"NO_ACTION\",\"resolutionNote\":\" \"}",
            "{\"status\":\"UNDER_REVIEW\",\"resolutionAction\":\"NO_ACTION\"}",
            "{\"status\":\"UNDER_REVIEW\",\"resolutionNote\":\"Review note\"}"
    })
    void rejectsInvalidStatusRequests(String body) throws Exception
    {
        mvc.perform(patch(STATUS_ENDPOINT, UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-VAL-001"));
    }

    @Test
    void requiresAdminAccessForStatusUpdates() throws Exception
    {
        UUID alertId = UUID.randomUUID();
        mvc.perform(patch(STATUS_ENDPOINT, alertId).contentType(MediaType.APPLICATION_JSON).content(START_REVIEW))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(STATUS_ENDPOINT, alertId).contentType(MediaType.APPLICATION_JSON).content(START_REVIEW)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(createStaff(StaffRole.REVISOR))))
                .andExpect(status().isForbidden());
        mvc.perform(patch(STATUS_ENDPOINT, "invalid-uuid").contentType(MediaType.APPLICATION_JSON)
                        .content(START_REVIEW).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isBadRequest());
        mvc.perform(patch(STATUS_ENDPOINT, alertId).contentType(MediaType.TEXT_PLAIN).content(START_REVIEW)
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isUnsupportedMediaType());
    }

    private UUID createEditorAlert(UUID editorId)
    {
        setRejections(editorId, 10);
        return jdbc.queryForObject("SELECT id FROM system_alerts WHERE target_user_id = ?", UUID.class, editorId);
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Alert Test User', ?, ?, true, ?)
                """, id, id, id + EMAIL_SUFFIX, passwords.encode("test-password"), role.name());
        return id;
    }

    private void setRejections(UUID userId, int count)
    {
        jdbc.update("UPDATE staff_users SET rejected_submission_count = ? WHERE id = ?", count, userId);
    }

    private int alertCount(UUID userId)
    {
        return jdbc.queryForObject(
                "SELECT count(*) FROM system_alerts WHERE target_user_id = ?", Integer.class, userId);
    }

    private String bearerToken(UUID userId)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(userId).orElseThrow());
    }
}
