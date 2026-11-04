package ps.qaryati.api.audit.domain;

import java.util.UUID;

/** Identifies the audited action, affected entity, and event metadata. */
public record AuditEvent(String action, String entityType, UUID entityId, String eventKind) {}
