package ps.qaryati.api.security.authentication.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class PasswordResetRequestPostgresTest extends PostgresIntegrationTest
{
    private static final String CORRELATION_ID = "reset-request-integration";

    @Autowired private PasswordResetRequestService service;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private WebApplicationContext context;
    private UUID userId;
    private String email;

    @BeforeEach
    void createStaffUser()
    {
        userId = UUID.randomUUID();
        email = userId + "@example.test";
        jdbc.update("""
                insert into staff_users(id, created_by_admin_id, full_name, email, password_hash, role)
                values (?, ?, 'Reset Test', ?, 'test-only-hash', 'EDITOR')
                """, userId, userId, email);
    }

    @Test
    void replacesOldActiveCodeAndCreatesOnlyOneActiveCodeAndJob()
    {
        jdbc.update("""
                insert into password_reset_codes(id, user_id, code_hash, status, created_at, expires_at)
                values (?, ?, 'old-hash', 'ACTIVE', now() - interval '3 minutes', now() + interval '17 minutes')
                """, UUID.randomUUID(), userId);

        service.requestPasswordReset(email, CORRELATION_ID);

        assertEquals(1, countCodes("ACTIVE"));
        assertEquals(1, countCodes("REVOKED"));
        assertEquals(1, jdbc.queryForObject("""
                select count(*) from password_setup_email_jobs j
                join password_reset_codes c on c.id = j.password_reset_code_id
                where c.user_id = ?
                """, Integer.class, userId));
    }

    @Test
    void concurrentRequestsCreateOneCodeDuringCooldown() throws Exception
    {
        try (var executor = Executors.newFixedThreadPool(2))
        {
            CountDownLatch start = new CountDownLatch(1);
            var first = executor.submit(() -> { start.await(); service.requestPasswordReset(email, CORRELATION_ID); return null; });
            var second = executor.submit(() -> { start.await(); service.requestPasswordReset(email, CORRELATION_ID); return null; });
            start.countDown();
            first.get(30, TimeUnit.SECONDS);
            second.get(30, TimeUnit.SECONDS);
        }

        assertEquals(1, countCodes("ACTIVE"));
        assertEquals(0, countCodes("REVOKED"));
        assertEquals(1, jdbc.queryForObject("select count(*) from password_reset_codes where user_id = ?",
                Integer.class, userId));
        assertEquals(1, jdbc.queryForObject("""
                select count(*) from audit_logs where action = 'PASSWORD_RESET_REQUESTED' and subject_user_id = ?
                """, Integer.class, userId));
    }

    @Test
    void anonymousHttpRequestsReturnTheSameResponseForKnownAndUnknownAccounts() throws Exception
    {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String knownResponse = mvc.perform(post("/api/v1/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$._links.confirm.method").value("POST"))
                .andReturn().getResponse().getContentAsString();
        String unknownResponse = mvc.perform(post("/api/v1/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.test\"}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        assertEquals(knownResponse, unknownResponse);
        assertEquals(1, countCodes("ACTIVE"));
    }

    private int countCodes(String status)
    {
        return jdbc.queryForObject("select count(*) from password_reset_codes where user_id = ? and status = ?",
                Integer.class, userId, status);
    }
}
