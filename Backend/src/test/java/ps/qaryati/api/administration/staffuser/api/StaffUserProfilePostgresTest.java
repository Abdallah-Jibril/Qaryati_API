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
import ps.qaryati.api.security.authentication.domain.StaffRole;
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
class StaffUserProfilePostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/users/{userId}";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String NAME_PATH = "$.fullName";
    private static final String EMAIL_PATH = "$.email";
    private static final String VALIDATION_ERROR = "QRY-VAL-001";
    private static final String ORIGINAL_NAME = "Original Staff Name";
    private static final String UPDATED_NAME = "Updated Staff Name";
    private static final String NAME_REQUEST = """
            {"fullName":"Updated Staff Name"}
            """;
    private static final String CORRELATION_ID = "staff-profile-test";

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
    void updatesBothFieldsAndAuditsTheirPreviousAndNewValues() throws Exception
    {
        UUID userId = createStaff(StaffRole.EDITOR);
        UUID codeId = createActiveResetCode(userId);
        String updatedEmail = "updated-" + email(userId);
        String body = """
                {"fullName":" Updated Staff Name ","email":"UPDATED-%s"}
                """.formatted(email(userId));

        update(userId, body)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath(NAME_PATH).value(UPDATED_NAME))
                .andExpect(jsonPath(EMAIL_PATH).value(updatedEmail))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/admin/users/" + userId))
                .andExpect(jsonPath("$._links.staffUsers.method").value("GET"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        var user = staffUsers.findById(userId).orElseThrow();
        assertEquals(UPDATED_NAME, user.getFullName());
        assertEquals(updatedEmail, user.getEmail());
        assertEquals(StaffRole.EDITOR, user.getRole());
        assertEquals("REVOKED", resetCodeStatus(codeId));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE actor_user_id = ? AND subject_user_id = ?
                  AND actor_role = 'ADMIN' AND action = 'STAFF_USER_UPDATED'
                  AND entity_type = 'STAFF_USER' AND entity_id = ? AND correlation_id = ?
                  AND before_data ->> 'fullName' = ? AND after_data ->> 'fullName' = ?
                  AND before_data ->> 'email' = ? AND after_data ->> 'email' = ?
                """, Integer.class, adminId, userId, userId, CORRELATION_ID,
                ORIGINAL_NAME, UPDATED_NAME, email(userId), updatedEmail));
    }

    @Test
    void updatesNameWithoutChangingEmailOrInvalidatingTheResetCode() throws Exception
    {
        UUID userId = createStaff(StaffRole.EDITOR);
        UUID codeId = createActiveResetCode(userId);
        update(userId, NAME_REQUEST)
                .andExpect(status().isOk())
                .andExpect(jsonPath(NAME_PATH).value(UPDATED_NAME))
                .andExpect(jsonPath(EMAIL_PATH).value(email(userId)));
        assertEquals("ACTIVE", resetCodeStatus(codeId));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE subject_user_id = ? AND action = 'STAFF_USER_UPDATED'
                  AND before_data ->> 'email' IS NULL AND after_data ->> 'email' IS NULL
                """, Integer.class, userId));
    }

    @Test
    void updatesEmailAloneAndTreatsAnEquivalentRetryAsANoOp() throws Exception
    {
        UUID userId = createStaff(StaffRole.REVISOR);
        String body = """
                {"email":"UPDATED-%s"}
                """.formatted(email(userId));
        update(userId, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath(NAME_PATH).value(ORIGINAL_NAME))
                .andExpect(jsonPath(EMAIL_PATH).value("updated-" + email(userId)));
        update(userId, body).andExpect(status().isOk());
        assertEquals(1, auditCount(userId));
    }

    @Test
    void returnsConflictAndRollsBackTheNameChangeAndAuditWhenEmailIsTaken() throws Exception
    {
        UUID userId = createStaff(StaffRole.EDITOR);
        UUID codeId = createActiveResetCode(userId);
        update(userId, """
                {"fullName":"Updated Staff Name","email":"%s"}
                """.formatted(email(adminId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ADMIN-002"));
        assertEquals(ORIGINAL_NAME, staffUsers.findById(userId).orElseThrow().getFullName());
        assertEquals("ACTIVE", resetCodeStatus(codeId));
        assertEquals(0, auditCount(userId));
    }

    @Test
    void returnsNotFoundForAnUnknownStaffUser() throws Exception
    {
        update(UUID.randomUUID(), NAME_REQUEST)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ADMIN-001"));
    }

    @Test
    void requiresAnAuthenticatedUser() throws Exception
    {
        mvc.perform(patch(ENDPOINT, adminId).contentType(MediaType.APPLICATION_JSON).content(NAME_REQUEST))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void requiresTheAdminRole(StaffRole role) throws Exception
    {
        UUID userId = createStaff(role);
        mvc.perform(patch(ENDPOINT, userId).header(HttpHeaders.AUTHORIZATION, bearerToken(userId))
                        .contentType(MediaType.APPLICATION_JSON).content(NAME_REQUEST))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "{\"fullName\":\"   \"}", "{\"email\":\"not-an-email\"}", "{\"email\":\"\"}"})
    void rejectsInvalidBodies(String body) throws Exception
    {
        update(adminId, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
    }

    @Test
    void rejectsInvalidStaffIdAndUnsupportedContentType() throws Exception
    {
        mvc.perform(patch(ENDPOINT, "not-a-uuid").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(NAME_REQUEST))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
        mvc.perform(patch(ENDPOINT, adminId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN).content(NAME_REQUEST))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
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
                VALUES (?, ?, ?, ?, 'unused-test-hash', ?)
                """, id, id, ORIGINAL_NAME, email(id), role.name());
        return id;
    }

    private UUID createActiveResetCode(UUID userId)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO password_reset_codes(id, user_id, code_hash, status, created_at, expires_at)
                VALUES (?, ?, 'unused-test-code', 'ACTIVE', now(), now() + interval '20 minutes')
                """, id, userId);
        return id;
    }

    private String resetCodeStatus(UUID codeId)
    {
        return jdbc.queryForObject("SELECT status FROM password_reset_codes WHERE id = ?", String.class, codeId);
    }

    private int auditCount(UUID userId)
    {
        return jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE subject_user_id = ? AND action = 'STAFF_USER_UPDATED'",
                Integer.class, userId
        );
    }

    private String bearerToken(UUID userId)
    {
        return "Bearer " + tokens.generateAccessToken(staffUsers.findById(userId).orElseThrow());
    }

    private String email(UUID userId)
    {
        return userId + "@example.test";
    }
}
