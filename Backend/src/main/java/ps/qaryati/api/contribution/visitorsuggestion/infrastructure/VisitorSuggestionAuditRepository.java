package ps.qaryati.api.contribution.visitorsuggestion.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class VisitorSuggestionAuditRepository {

    private final JdbcTemplate jdbcTemplate;

    public VisitorSuggestionAuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void recordSubmission(UUID suggestionId, String correlationId) {
        String sql = """
                INSERT INTO audit_logs (
                    actor_type,
                    action,
                    outcome,
                    entity_type,
                    suggestion_id,
                    entity_id,
                    correlation_id
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                "ANONYMOUS_VISITOR",
                "SUGGESTION_SUBMITTED",
                "SUCCESS",
                "VISITOR_SUGGESTION",
                suggestionId,
                suggestionId,
                correlationId
        );
    }
}