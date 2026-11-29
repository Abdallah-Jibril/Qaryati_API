package ps.qaryati.api.audit.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit facts safe to expose after applying the caller’s visibility scope.
 *
 * @param id the identifier of the requested record
 * @param occurredAt the occurred at supplied to this operation
 * @param actorId the staff member whose action is recorded
 * @param actorType the actor type supplied to this operation
 * @param actorRole the actor role supplied to this operation
 * @param action the action supplied to this operation
 * @param outcome the outcome supplied to this operation
 * @param villageId the village ID
 * @param resourceType the resource type supplied to this operation
 * @param resourceId the resource ID ID
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuditLogEntry(
        UUID id,
        Instant occurredAt,
        UUID actorId,
        String actorType,
        String actorRole,
        String action,
        String outcome,
        UUID villageId,
        String resourceType,
        UUID resourceId
)
{
}
