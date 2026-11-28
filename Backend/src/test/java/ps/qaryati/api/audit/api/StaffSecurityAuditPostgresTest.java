package ps.qaryati.api.audit.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.application.PasswordSetupCodeCipher;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class StaffSecurityAuditPostgresTest extends PostgresIntegrationTest
{
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String RESET_REQUEST = "/api/v1/auth/password-reset/request";
    private static final String RESET_CONFIRM = "/api/v1/auth/password-reset/confirm";
    private static final String STAFF_USERS = "/api/v1/admin/users";
    private static final String AUDIT_LOGS = "/api/v1/audit-logs";
    private static final String TEST_PASSWORD = "AuditTestPassword1!";
    private static final String NEW_PASSWORD = "AuditNewPassword2!";
    private static final String LOGIN_FAILED = "STAFF_LOGIN_FAILED";
    private static final String LOGIN_SUCCEEDED = "STAFF_LOGIN_SUCCEEDED";
    private static final String PASSWORD_RESET_COMPLETED = "PASSWORD_RESET_COMPLETED";
    private static final String CREATED = "STAFF_USER_CREATED";
    private static final String SUCCESS = "SUCCESS";
    private static final String BEFORE = "before_snapshot";
    private static final String AFTER = "after_snapshot";

    @Autowired private WebApplicationContext context;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private StaffUserRepository staffUsers;
    @Autowired private JwtTokenService tokens;
    @Autowired private PasswordEncoder passwords;
    @Autowired private PasswordSetupCodeCipher cipher;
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
    void recordsAccountCreationUnderTheAdminAndExcludesDuplicateRequests() throws Exception
    {
        UUID admin = staff(StaffRole.ADMIN);
        String token = "Bearer " + tokens.generateAccessToken(staffUsers.findById(admin).orElseThrow());
        String correlation = correlationId();
        Map<String, String> body = Map.of("fullName", "New Audit Staff", "email", email(UUID.randomUUID()), "role", "EDITOR");
        String response = mvc.perform(send(STAFF_USERS, body, correlation).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID created = UUID.fromString(json.readTree(response).required("id").asString());

        var entry = assertEntry(correlation, CREATED, SUCCESS, admin, created, StaffRole.ADMIN);
        assertNull(entry.get(BEFORE));
        var after = json.readTree((String) entry.get(AFTER));
        assertEquals("EDITOR", after.required("role").asString());
        assertEquals("ACTIVE", after.required("status").asString());
        assertEquals(2, after.size());

        String duplicate = correlationId();
        mvc.perform(send(STAFF_USERS, body, duplicate).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict());
        assertNoAuditEntries(duplicate);

        mvc.perform(get(AUDIT_LOGS).param("actorId", admin.toString()).param("action", CREATED)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].resourceId").value(created.toString()));
    }

    @Test
    void recordsOneResetRequestAndSuccessfulConfirmationWithOnlyLockState() throws Exception
    {
        UUID user = staff(StaffRole.EDITOR);
        jdbc.update("""
                UPDATE staff_users SET account_locked = true, locked_at = CURRENT_TIMESTAMP,
                                       failed_login_attempts = 5 WHERE id = ?
                """, user);
        String request = correlationId();
        mvc.perform(send(RESET_REQUEST, Map.of("email", email(user)), request))
                .andExpect(status().isAccepted());
        assertEntry(request, "PASSWORD_RESET_REQUESTED", SUCCESS, null, user, null);

        String cooldown = correlationId();
        mvc.perform(send(RESET_REQUEST, Map.of("email", email(user)), cooldown))
                .andExpect(status().isAccepted());
        assertNoAuditEntries(cooldown);

        String unknown = correlationId();
        mvc.perform(send(RESET_REQUEST, Map.of("email", email(UUID.randomUUID())), unknown))
                .andExpect(status().isAccepted());
        assertNoAuditEntries(unknown);

        String code = scheduledCode(user);
        String wrongCode = "000000".equals(code) ? "111111" : "000000";
        String failed = correlationId();
        mvc.perform(send(RESET_CONFIRM, confirmation(user, wrongCode), failed))
                .andExpect(status().isBadRequest());
        assertNoAuditEntries(failed);

        String confirmed = correlationId();
        mvc.perform(send(RESET_CONFIRM, confirmation(user, code), confirmed))
                .andExpect(status().isOk());
        var reset = assertEntry(confirmed, PASSWORD_RESET_COMPLETED, SUCCESS, user, user, StaffRole.EDITOR);
        var before = json.readTree((String) reset.get(BEFORE));
        var after = json.readTree((String) reset.get(AFTER));
        assertEquals(5, before.required("failedLoginAttempts").asInt());
        assertEquals(0, after.required("failedLoginAttempts").asInt());
        assertTrue(before.required("locked").asBoolean());
        assertFalse(after.required("locked").asBoolean());
        assertEquals(3, before.size());
        assertEquals(3, after.size());

        String success = correlationId();
        mvc.perform(send(LOGIN, Map.of("email", email(user), "password", NEW_PASSWORD), success))
                .andExpect(status().isOk());
        var login = assertEntry(success, LOGIN_SUCCEEDED, SUCCESS, user, user, StaffRole.EDITOR);
        assertNull(login.get(BEFORE));
        assertNull(login.get(AFTER));
    }

    @Test
    void recordsFailedAndDeniedLoginsAfterTheRequestTransactionFinishes() throws Exception
    {
        UUID user = staff(StaffRole.REVISOR);
        String wrongPassword = correlationId();
        mvc.perform(send(LOGIN, Map.of("email", email(user), "password", "WrongPassword1!"), wrongPassword))
                .andExpect(status().isUnauthorized());
        var wrong = assertEntry(wrongPassword, LOGIN_FAILED, "FAILURE", null, user, null);
        assertNull(wrong.get(BEFORE));
        assertNull(wrong.get(AFTER));

        String unknown = correlationId();
        mvc.perform(send(LOGIN, Map.of("email", email(UUID.randomUUID()), "password", TEST_PASSWORD), unknown))
                .andExpect(status().isUnauthorized());
        assertEntry(unknown, LOGIN_FAILED, "FAILURE", null, null, null);

        jdbc.update("UPDATE staff_users SET account_status = 'SUSPENDED' WHERE id = ?", user);
        String denied = correlationId();
        mvc.perform(send(LOGIN, Map.of("email", email(user), "password", TEST_PASSWORD), denied))
                .andExpect(status().isForbidden());
        var inactive = assertEntry(denied, LOGIN_FAILED, "DENIED", null, user, null);
        assertEquals("ACCOUNT_NOT_ACTIVE", inactive.get("event_kind"));
    }

    private Map<String, Object> assertEntry(String correlation, String action, String outcome,
                                           UUID actor, UUID subject, StaffRole role)
    {
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT action, outcome, actor_user_id, actor_type, actor_role, subject_user_id,
                       before_data::text AS before_snapshot, after_data::text AS after_snapshot,
                       metadata ->> 'eventKind' AS event_kind
                FROM audit_logs WHERE correlation_id = ?
                """, correlation);
        assertEquals(action, row.get("action"));
        assertEquals(outcome, row.get("outcome"));
        assertEquals(actor, row.get("actor_user_id"));
        assertEquals(actor == null ? "SYSTEM" : "STAFF_USER", row.get("actor_type"));
        assertEquals(role == null ? null : role.name(), row.get("actor_role"));
        assertEquals(subject, row.get("subject_user_id"));
        return row;
    }

    private void assertNoAuditEntries(String correlation)
    {
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM audit_logs WHERE correlation_id = ?",
                Integer.class, correlation));
    }

    private String scheduledCode(UUID user)
    {
        var row = jdbc.queryForMap("""
                SELECT j.encrypted_code, j.encryption_nonce
                FROM password_setup_email_jobs j
                JOIN password_reset_codes c ON c.id = j.password_reset_code_id
                WHERE c.user_id = ? AND c.status = 'ACTIVE'
                """, user);
        return cipher.decrypt((byte[]) row.get("encrypted_code"), (byte[]) row.get("encryption_nonce"));
    }

    private Map<String, String> confirmation(UUID user, String code)
    {
        return Map.of("email", email(user), "code", code, "newPassword", NEW_PASSWORD, "confirmPassword", NEW_PASSWORD);
    }

    private MockHttpServletRequestBuilder send(String path, Map<String, String> body, String correlation)
    {
        return post(path).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))
                .header(CorrelationIdFilter.HEADER_NAME, correlation);
    }

    private UUID staff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, password_set, role)
                VALUES (?, ?, 'Audit Security Test User', ?, ?, true, ?)
                """, id, id, email(id), passwords.encode(TEST_PASSWORD), role.name());
        return id;
    }

    private String email(UUID user)
    {
        return user + "@example.test";
    }

    private String correlationId()
    {
        return UUID.randomUUID().toString();
    }
}
