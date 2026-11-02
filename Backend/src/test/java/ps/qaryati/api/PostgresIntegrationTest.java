package ps.qaryati.api;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailSender;

/**
 * Shares one isolated database for the lifetime of the test JVM, including cached
 * Spring contexts. Testcontainers cleans it up when the JVM exits.
 */
public abstract class PostgresIntegrationTest {

    // Exercise the real password setup service without sending external email.
    @MockitoBean
    private PasswordSetupEmailSender passwordSetupEmailSender;

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("qaryati_integration")
            .withUsername("qaryati_test")
            .withPassword("qaryati_test");

    @DynamicPropertySource
    static void isolatedDatasource(DynamicPropertyRegistry registry) {
        POSTGRES.start();
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.flyway.locations", () -> "classpath:db/migration");
        registry.add("spring.sql.init.mode", () -> "never");
        registry.add("JWT_SECRET", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        registry.add("PASSWORD_SETUP_ENCRYPTION_KEY", () -> "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    }
}
