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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.security.authentication.application.JwtTokenService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class StaffUserRolePostgresTest extends PostgresIntegrationTest
{
    private static final String ENDPOINT = "/api/v1/admin/users/{userId}/role";
    private static final String ERROR_CODE = "$.errorCode";
    private static final String CURRENT_ROLE = "$.currentRole";
    private static final String VALIDATION_ERROR = "QRY-VAL-001";
    private static final String OPEN_WORK = "QRY-ADMIN-005";
    private static final String CORRELATION_ID = "staff-role-test";
    private static final String REVISOR_BODY = "{\"role\":\"REVISOR\"}";
    private static final String EDITOR_BODY = "{\"role\":\"EDITOR\"}";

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
    void changesRoleRevokesThePriorTokenAndAuditsTheTransition() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        UUID historicalRequestId = createContentRequest(editorId, "CLOSED");
        String oldToken = bearerToken(editorId);

        update(editorId, REVISOR_BODY)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.userId").value(editorId.toString()))
                .andExpect(jsonPath("$.previousRole").value("EDITOR"))
                .andExpect(jsonPath(CURRENT_ROLE).value("REVISOR"))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/admin/users/" + editorId))
                .andExpect(jsonPath("$._links.staffUsers.method").value("GET"));

        assertEquals(StaffRole.REVISOR, staffUser(editorId).getRole());
        assertEquals(1L, staffUser(editorId).getTokenVersion());
        assertEquals(editorId, jdbc.queryForObject(
                "SELECT assigned_editor_id FROM village_content_requests WHERE id = ?",
                UUID.class, historicalRequestId));
        assertEquals(1, jdbc.queryForObject("""
                SELECT count(*) FROM audit_logs
                WHERE actor_user_id = ? AND subject_user_id = ?
                  AND actor_role = 'ADMIN' AND action = 'STAFF_ROLE_CHANGED'
                  AND entity_type = 'STAFF_USER' AND entity_id = ? AND correlation_id = ?
                  AND before_data ->> 'role' = 'EDITOR' AND after_data ->> 'role' = 'REVISOR'
                """, Integer.class, adminId, editorId, editorId, CORRELATION_ID));

        mvc.perform(get("/api/v1/editor/drafts").header(HttpHeaders.AUTHORIZATION, oldToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/editor/drafts").header(HttpHeaders.AUTHORIZATION, bearerToken(editorId)))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void protectsTheLastActiveAdminEvenWithSuspendedAdmins() throws Exception
    {
        createStaff(StaffRole.ADMIN);
        jdbc.update("UPDATE staff_users SET account_status = 'SUSPENDED' WHERE role = 'ADMIN' AND id <> ?", adminId);

        update(adminId, EDITOR_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ADMIN-004"));
        assertEquals(StaffRole.ADMIN, staffUser(adminId).getRole());
        assertEquals(0, auditCount(adminId));
    }

    @Test
    void acceptsAnUnchangedRoleEvenWhenTheUserHasOpenWork() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        createContentRequest(editorId, "DRAFT");

        update(editorId, EDITOR_BODY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previousRole").value("EDITOR"))
                .andExpect(jsonPath(CURRENT_ROLE).value("EDITOR"));
        assertEquals(0L, staffUser(editorId).getTokenVersion());
        assertEquals(0, auditCount(editorId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAFT", "PENDING_REVIEW"})
    void blocksChangesWhileAnEditorHasOpenWork(String workStatus) throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        createContentRequest(editorId, workStatus);

        update(editorId, REVISOR_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value(OPEN_WORK));
        assertEquals(StaffRole.EDITOR, staffUser(editorId).getRole());
        assertEquals(0L, staffUser(editorId).getTokenVersion());
        assertEquals(0, auditCount(editorId));
    }

    @Test
    void blocksChangesWhileARevisorHasAnOpenReview() throws Exception
    {
        UUID revisorId = createStaff(StaffRole.REVISOR);
        UUID requestId = createContentRequest(createStaff(StaffRole.EDITOR), "PENDING_REVIEW");
        jdbc.update("""
                INSERT INTO review_cycles(
                    request_id, reviewer_id, cycle_number, submitted_at,
                    content_snapshot, source_snapshot, snapshot_hash
                )
                VALUES (?, ?, 1, now(), '{}'::jsonb, '{}'::jsonb, 'role-test')
                """, requestId, revisorId);

        update(revisorId, EDITOR_BODY)
                .andExpect(status().isConflict())
                .andExpect(jsonPath(ERROR_CODE).value(OPEN_WORK));
        assertEquals(StaffRole.REVISOR, staffUser(revisorId).getRole());
        assertEquals(0, auditCount(revisorId));
    }

    @Test
    void promotesAStaffMemberAndAllowsThemToUseAdminEndpointsAfterSigningInAgain() throws Exception
    {
        UUID revisorId = createStaff(StaffRole.REVISOR);

        update(revisorId, "{\"role\":\"ADMIN\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath(CURRENT_ROLE).value("ADMIN"));
        mvc.perform(get("/api/v1/admin/users/{userId}", revisorId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(revisorId)))
                .andExpect(status().isOk());
    }

    @Test
    void serializesConcurrentDemotionsAndRechecksTheActingAdmin() throws Exception
    {
        UUID secondAdminId = createStaff(StaffRole.ADMIN);
        String secondToken = bearerToken(secondAdminId);
        var start = new CountDownLatch(1);
        try (var callers = Executors.newVirtualThreadPerTaskExecutor())
        {
            var first = callers.submit(() -> demoteAfterSignal(start, secondAdminId, adminToken));
            var second = callers.submit(() -> demoteAfterSignal(start, adminId, secondToken));
            start.countDown();

            List<Integer> results = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            assertEquals(1, results.stream().filter(code -> code == 200).count());
            assertTrue(results.stream().anyMatch(Set.of(401, 403)::contains));
        }
        assertEquals(Set.of(StaffRole.ADMIN, StaffRole.EDITOR),
                Set.copyOf(List.of(staffUser(adminId).getRole(), staffUser(secondAdminId).getRole())));
        assertEquals(1, auditCount(adminId) + auditCount(secondAdminId));
    }

    @Test
    void rejectsAnAdminWhoIsNoLongerActiveAtMutationTime() throws Exception
    {
        UUID editorId = createStaff(StaffRole.EDITOR);
        // Preserve the token version to exercise the transactional authorization check.
        jdbc.update("UPDATE staff_users SET account_status = 'SUSPENDED' WHERE id = ?", adminId);

        update(editorId, REVISOR_BODY)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
        assertEquals(StaffRole.EDITOR, staffUser(editorId).getRole());
    }

    @Test
    void requiresAuthentication() throws Exception
    {
        mvc.perform(patch(ENDPOINT, adminId).contentType(MediaType.APPLICATION_JSON).content(REVISOR_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-004"));
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"EDITOR", "REVISOR"})
    void rejectsNonAdminTokens(StaffRole role) throws Exception
    {
        UUID userId = createStaff(role);
        performUpdate(userId, REVISOR_BODY, bearerToken(userId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-AUTH-005"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "{\"role\":\"REVIEWER\"}", "{\"role\":1}", "{\"role\":null}"})
    void rejectsInvalidRequestBodies(String body) throws Exception
    {
        update(adminId, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
    }

    @Test
    void distinguishesMalformedIdsFromUnknownStaffAccounts() throws Exception
    {
        mvc.perform(patch(ENDPOINT, "not-a-uuid").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(REVISOR_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
        update(UUID.randomUUID(), REVISOR_BODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath(ERROR_CODE).value("QRY-ADMIN-001"));
    }

    @Test
    void rejectsUnsupportedContentTypes() throws Exception
    {
        mvc.perform(patch(ENDPOINT, adminId).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.TEXT_PLAIN).content(REVISOR_BODY))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath(ERROR_CODE).value(VALIDATION_ERROR));
    }

    private int demoteAfterSignal(CountDownLatch start, UUID target, String token) throws Exception
    {
        if (!start.await(10, TimeUnit.SECONDS))
        {
            throw new IllegalStateException("The demotion requests did not start.");
        }
        return performUpdate(target, EDITOR_BODY, token).andReturn().getResponse().getStatus();
    }

    private ResultActions update(UUID userId, String body) throws Exception
    {
        return performUpdate(userId, body, adminToken);
    }

    private ResultActions performUpdate(UUID userId, String body, String token) throws Exception
    {
        return mvc.perform(patch(ENDPOINT, userId)
                .header(HttpHeaders.AUTHORIZATION, token)
                .header(CorrelationIdFilter.HEADER_NAME, CORRELATION_ID)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private UUID createStaff(StaffRole role)
    {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO staff_users(id, created_by_admin_id, full_name, email, password_hash, role)
                VALUES (?, ?, 'Role Test User', ?, 'unused-test-hash', ?)
                """, id, id, id + "@example.test", role.name());
        return id;
    }

    private UUID createContentRequest(UUID editorId, String workStatus)
    {
        UUID id = UUID.randomUUID();
        UUID villageId = jdbc.queryForObject("SELECT id FROM villages ORDER BY id LIMIT 1", UUID.class);
        jdbc.update("""
                INSERT INTO village_content_requests(
                    id, village_id, created_by_staff_id, assigned_editor_id,
                    type, status, title, submitted_at, closed_at
                )
                VALUES (?, ?, ?, ?, 'UPDATE_VILLAGE', ?, 'Role test request', now(), now())
                """, id, villageId, editorId, editorId, workStatus);
        return id;
    }

    private int auditCount(UUID userId)
    {
        return jdbc.queryForObject(
                "SELECT count(*) FROM audit_logs WHERE subject_user_id = ? AND action = 'STAFF_ROLE_CHANGED'",
                Integer.class, userId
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
