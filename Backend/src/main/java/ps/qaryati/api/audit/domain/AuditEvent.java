package ps.qaryati.api.audit.domain;

import java.util.UUID;

/** Identifies the audited action, affected entity, and event metadata. */
public record AuditEvent(String action, String entityType, UUID entityId, String eventKind, Outcome outcome)
{
    public enum Outcome { SUCCESS, FAILURE, DENIED }

    public AuditEvent(String action, String entityType, UUID entityId, String eventKind)
    {
        this(action, entityType, entityId, eventKind, Outcome.SUCCESS);
    }
}
