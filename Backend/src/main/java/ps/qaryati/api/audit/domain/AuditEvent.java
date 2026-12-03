package ps.qaryati.api.audit.domain;

import java.util.UUID;

/** Identifies the audited action, affected entity, and event metadata. */
public record AuditEvent(String action, String entityType, UUID entityId, String eventKind, Outcome outcome)
{
    /** Allowed outcome values for audit event. */
    public enum Outcome { SUCCESS, FAILURE, DENIED }

    /**
     * Creates an audit event with its required collaborators or values.
     *
     * @param action the action supplied to this operation
     * @param entityType the entity type supplied to this operation
     * @param entityId the entity ID ID
     * @param eventKind the event kind supplied to this operation
     */
    public AuditEvent(String action, String entityType, UUID entityId, String eventKind)
    {
        this(action, entityType, entityId, eventKind, Outcome.SUCCESS);
    }
}
