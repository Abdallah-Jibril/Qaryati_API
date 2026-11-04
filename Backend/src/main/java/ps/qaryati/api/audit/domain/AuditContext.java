package ps.qaryati.api.audit.domain;

import java.util.UUID;

/** Identity and request context shared by events within an editor transaction. */
public record AuditContext(UUID editor, UUID village, UUID request, String correlation) {}
