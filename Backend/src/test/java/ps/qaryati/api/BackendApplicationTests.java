package ps.qaryati.api;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.security.authentication.application.PasswordSetupCodeCipher;
import ps.qaryati.api.security.authentication.application.PasswordSetupService;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class BackendApplicationTests extends PostgresIntegrationTest {

    @Autowired
    private Flyway flyway;

    @Autowired private PasswordSetupService passwordSetupService;
    @Autowired private PasswordSetupCodeCipher codeCipher;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @Test
    @Transactional
    void passwordSetupPersistsEncryptedEmailJobAndHashedCode() {
        UUID userId = UUID.randomUUID();
        jdbc.update("""
                insert into staff_users(id, created_by_admin_id, full_name, email, password_hash, role)
                values (?, ?, 'Setup Test', ?, 'temporary-hash', 'EDITOR')
                """, userId, userId, userId + "@example.test");

        passwordSetupService.scheduleInitialPasswordSetup(userId);
        entityManager.flush();

        var row = jdbc.queryForMap("""
                select c.code_hash, c.status as code_status, j.status as job_status,
                       j.encrypted_code, j.encryption_nonce
                from password_reset_codes c
                join password_setup_email_jobs j on j.password_reset_code_id = c.id
                where c.user_id = ?
                """, userId);
        String code = codeCipher.decrypt((byte[]) row.get("encrypted_code"),
                (byte[]) row.get("encryption_nonce"));
        assertTrue(code.matches("\\d{6}"));
        assertTrue(passwordEncoder.matches(code, (String) row.get("code_hash")));
        assertEquals("ACTIVE", row.get("code_status"));
        assertEquals("PENDING", row.get("job_status"));
    }

    @Test
    void contextLoads() {
        assertEquals(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13"),
                Arrays.stream(flyway.info().applied())
                        .map(migration -> migration.getVersion().toString())
                        .toList());
        assertEquals(0, flyway.info().pending().length);
    }

}
