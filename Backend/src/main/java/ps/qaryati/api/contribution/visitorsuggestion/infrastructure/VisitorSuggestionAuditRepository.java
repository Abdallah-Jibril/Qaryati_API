package ps.qaryati.api.contribution.visitorsuggestion.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/** Records an anonymous suggestion submission in the audit history. */
@Repository
public class VisitorSuggestionAuditRepository {

    private final JdbcTemplate jdbcTemplate;

    /**
     * Creates a visitor suggestion audit repository with its required collaborators or values.
     *
     * @param jdbcTemplate the jdbc template used by this component
     */
    public VisitorSuggestionAuditRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Records the anonymous proposal submission and its correlation identifier.
     *
     * @param suggestionId the visitor suggestion ID
     * @param correlationId the correlation identifier for tracing the request
     */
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