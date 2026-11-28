package ps.qaryati.api.audit.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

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
