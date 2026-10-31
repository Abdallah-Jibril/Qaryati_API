package ps.qaryati.api.contribution.visitorsuggestion.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import ps.qaryati.api.contribution.visitorsuggestion.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionAuditRepository;

import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class VisitorSuggestionRollbackIntegrationTest {

    private static final String TEST_CORRELATION_ID =
            "rollback-test-correlation";

    @Autowired
    private VisitorSuggestionCommandService service;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private VisitorSuggestionAuditRepository auditRepository;

    @BeforeEach
    void verifyTestDatabase() {

        String expectedHost =
                System.getenv("QARYATI_TEST_DB_HOST");

        assertNotNull(
                expectedHost,
                "QARYATI_TEST_DB_HOST must be configured"
        );

        assertFalse(
                expectedHost.isBlank(),
                "QARYATI_TEST_DB_HOST must not be blank"
        );

        String jdbcUrl = jdbcTemplate.execute(
                (org.springframework.jdbc.core.ConnectionCallback<String>)
                        connection -> connection.getMetaData().getURL()
        );

        assertNotNull(jdbcUrl);

        URI databaseUri = URI.create(
                jdbcUrl.replaceFirst("^jdbc:", "")
        );

        assertEquals(
                expectedHost,
                databaseUri.getHost(),
                "Refusing to run against an unexpected database host"
        );
    }

    @Test
    void shouldRollbackSuggestionWhenAuditFails() {

        UUID governorateId = jdbcTemplate.queryForObject(
                "SELECT id FROM governorates LIMIT 1",
                UUID.class
        );

        assertNotNull(governorateId);

        String uniqueName =
                "Rollback Test " + UUID.randomUUID();

        NewVillageSuggestionRequest request =
                new NewVillageSuggestionRequest(
                        governorateId,
                        "قرية اختبار",
                        uniqueName,
                        SuggestionSourceType.URL,
                        "https://example.org/rollback-test",
                        "Rollback Test Source",
                        "Test location",
                        null,
                        null,
                        "Testing transaction rollback"
                );

        doThrow(
                new DataIntegrityViolationException(
                        "Simulated audit failure"
                )
        )
                .when(auditRepository)
                .recordSubmission(
                        any(UUID.class),
                        any(String.class)
                );

        assertThrows(
                DataIntegrityViolationException.class,
                () -> service.submitNewVillage(
                        request,
                        TEST_CORRELATION_ID
                )
        );

        Integer savedCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM visitor_suggestions
                WHERE suggested_english_name = ?
                """,
                Integer.class,
                uniqueName
        );

        assertEquals(
                0,
                savedCount,
                "Suggestion must be rolled back when audit fails"
        );
    }
}