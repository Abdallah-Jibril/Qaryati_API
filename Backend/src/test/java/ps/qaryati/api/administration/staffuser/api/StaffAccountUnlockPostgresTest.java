package ps.qaryati.api.administration.staffuser.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class StaffAccountUnlockPostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/users/{userId}/unlock";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String VALIDATION_ERROR = "QRY-VAL-001";
    private static final String CORRELATION_ID = "staff-unlock-test";
    private static final String REASON = "Staff identity verified";
    private static final String BODY = """
            {"reason":" Staff identity verified "}
            """;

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
        adminId = createStaff(StaffRole.ADMIN, AccountStatus.ACTIVE, false);
        adminToken = bearerToken(adminId);
    }

    @ParameterizedTest
    @EnumSource(AccountStatus.class)
    void clearsTheSecurityLockAndRecordsTheReason(AccountStatus accountStatus) throws Exception
    {
        UUID userId = createStaff(StaffRole.EDITOR, accountStatus, true);
        StaffUser before = staffUsers.findById(userId).orElseThrow();

        unlock(userId, BODY)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.failedLoginAttempts").value(0))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/admin/users/" + userId))
                .andExpect(jsonPath("$._links.staffUsers.method").value("GET"));

        StaffUser after = staffUsers.findById(userId).orElseThrow();
        assertFalse(after.isLocked());
        assertNull(after.getLockedAt());
        assertEquals(0, after.getFailedLoginAttempts());
        assertEquals(before.getRole(), after.getRole());
        assertEquals(accountStatus, after.getAccountStatus());
        assertEquals(before.getPasswordHash(), after.getPasswordHash());
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE actor_user_id = ? AND subject_user_id = ?
                  AND actor_role = 'ADMIN' AND action = 'STAFF_ACCOUNT_UNLOCKED'
                  AND entity_type = 'STAFF_USER' AND entity_id = ? AND correlation_id = ?
                  AND before_data ->> 'locked' = 'true'
                  AND before_data ->> 'failedLoginAttempts' = '5'
                  AND before_data ->> 'lockedAt' IS NOT NULL
                  AND after_data ->> 'locked' = 'false'
                  AND after_data ->> 'failedLoginAttempts' = '0'
                  AND after_data ->> 'reason' = ?
                """, Integer.class, adminId, userId, userId, CORRELATION_ID, REASON));
    }

    @Test
    void rejectsRepeatUnlockWithoutWritingAnotherEvent() throws Exception
    {
        UUID userId = createStaff(StaffRole.REVISOR, AccountStatus.ACTIVE, true);
        unlock(userId, BODY).andExpect(status().isOk());
        unlock(userId, BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ADMIN-006"));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs WHERE action = 'STAFF_ACCOUNT_UNLOCKED' AND subject_user_id = ?
                """, Integer.class, userId));
    }

    @Test
    void distinguishesMalformedIdsFromUnknownStaffAccounts() throws Exception
    {
        unlock("not-a-uuid", BODY)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
        unlock(UUID.randomUUID(), BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ADMIN-001"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "{\"reason\":null}", "{\"reason\":\"   \"}"})
    void rejectsInvalidBodies(String body) throws Exception
    {
        unlock(adminId, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
    }

    @Test
    void limitsReasonLengthAndRequiresJson() throws Exception
    {
        unlock(adminId, "{\"reason\":\"" + "x".repeat(501) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
        mvc.perform(patch(ENDPOINT, adminId)
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN).content(BODY))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void requiresABearerToken() throws Exception
    {
        mvc.perform(patch(ENDPOINT, adminId).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void requiresAdminAccess(StaffRole role) throws Exception
    {
        UUID userId = createStaff(role, AccountStatus.ACTIVE, false);
        mvc.perform(patch(ENDPOINT, userId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(userId))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    private ResultActions unlock(Object userId, String body) throws Exception
    {
        return mvc.perform(patch(ENDPOINT, userId)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private UUID createStaff(StaffRole role, AccountStatus accountStatus, boolean locked)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(
                    id, created_by_admin_id, full_name, email, password_hash, role, account_status,
                    account_locked, failed_login_attempts, locked_at
                )
                VALUES (?, ?, 'Unlock Test User', ?, 'unused-test-hash', ?, ?, ?, ?,
                        CASE WHEN ? THEN CURRENT_TIMESTAMP ELSE NULL END)
                """, id, id, id + "@example.test", role.name(), accountStatus.name(), locked, locked ? 5 : 0, locked);
        return id;
    }

    private String bearerToken(UUID id)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(id).orElseThrow());
    }
}
