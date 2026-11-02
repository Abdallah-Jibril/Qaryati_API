package ps.qaryati.api.contribution.visitorsuggestion.infrastructure;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class VisitorSuggestionAuditRepositoryTest {

    private JdbcTemplate jdbcTemplate;
    private VisitorSuggestionAuditRepository auditRepository;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        auditRepository = new VisitorSuggestionAuditRepository(jdbcTemplate);
    }

    @Test
    void shouldRecordSubmissionWithCorrectAuditData() {

        UUID suggestionId = UUID.randomUUID();
        String correlationId = "test-correlation-123";

        auditRepository.recordSubmission(suggestionId, correlationId);

        ArgumentCaptor<String> sqlCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(jdbcTemplate, times(1)).update(
                sqlCaptor.capture(),
                eq("ANONYMOUS_VISITOR"),
                eq("SUGGESTION_SUBMITTED"),
                eq("SUCCESS"),
                eq("VISITOR_SUGGESTION"),
                eq(suggestionId),
                eq(suggestionId),
                eq(correlationId)
        );

        String sql = sqlCaptor.getValue();

        assertAll(
                () -> assertTrue(sql.contains("INSERT INTO audit_logs")),
                () -> assertTrue(sql.contains("actor_type")),
                () -> assertTrue(sql.contains("action")),
                () -> assertTrue(sql.contains("outcome")),
                () -> assertTrue(sql.contains("entity_type")),
                () -> assertTrue(sql.contains("suggestion_id")),
                () -> assertTrue(sql.contains("entity_id")),
                () -> assertTrue(sql.contains("correlation_id"))
        );
    }

    @Test
    void shouldRecordSubmissionWithNullCorrelationId() {

        UUID suggestionId = UUID.randomUUID();

        auditRepository.recordSubmission(suggestionId, null);

        verify(jdbcTemplate, times(1)).update(
                anyString(),
                eq("ANONYMOUS_VISITOR"),
                eq("SUGGESTION_SUBMITTED"),
                eq("SUCCESS"),
                eq("VISITOR_SUGGESTION"),
                eq(suggestionId),
                eq(suggestionId),
                isNull()
        );
    }

    @Test
    void shouldPropagateDatabaseFailure() {

        UUID suggestionId = UUID.randomUUID();
        String correlationId = "test-correlation-456";

        when(jdbcTemplate.update(
                anyString(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        )).thenThrow(new RuntimeException("Database error"));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> auditRepository.recordSubmission(
                        suggestionId,
                        correlationId
                )
        );

        assertEquals("Database error", exception.getMessage());
    }
}