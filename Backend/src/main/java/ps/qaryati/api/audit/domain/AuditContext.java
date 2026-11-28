package ps.qaryati.api.audit.domain;

import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.util.UUID;

/** Identity and request context shared by staff audit events. */
public record AuditContext(
        UUID actorUserId,
        StaffRole actorRole,
        UUID subjectUserId,
        UUID village,
        UUID request,
        String correlation
)
{
    public AuditContext(UUID editorId, UUID village, UUID request, String correlation)
    {
        this(editorId, StaffRole.EDITOR, null, village, request, correlation);
    }

    public AuditContext(UUID actorUserId, String actorRole, UUID village, UUID request, String correlation)
    {
        this(actorUserId, StaffRole.valueOf(actorRole), null, village, request, correlation);
    }

    public static AuditContext system(UUID subjectUserId, String correlation)
    {
        return new AuditContext(null, null, subjectUserId, null, null, correlation);
    }

    public static AuditContext staff(UUID userId, StaffRole role, String correlation)
    {
        return new AuditContext(userId, role, userId, null, null, correlation);
    }
}
