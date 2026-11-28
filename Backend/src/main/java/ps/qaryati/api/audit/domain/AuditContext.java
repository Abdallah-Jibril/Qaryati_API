package ps.qaryati.api.audit.domain;

import java.util.UUID;

/** Identity and request context shared by audited staff transactions. */
public record AuditContext(UUID actorUserId, String actorRole, UUID village, UUID request, String correlation)
{
    public AuditContext(UUID editor, UUID village, UUID request, String correlation)
    {
        this(editor, "EDITOR", village, request, correlation);
    }
}
