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
    /**
     * Creates an audit context from the supplied values.
     *
     * @param editorId the editor account ID
     * @param village the village ID
     * @param request the request values validated before applying the operation
     * @param correlation the correlation identifier for tracing the request
     */
    public AuditContext(UUID editorId, UUID village, UUID request, String correlation)
    {
        this(editorId, StaffRole.EDITOR, null, village, request, correlation);
    }

    /**
     * Creates an audit context from the supplied values.
     *
     * @param actorUserId the staff member whose action is recorded
     * @param actorRole the actor role supplied to this operation
     * @param village the village ID
     * @param request the request values validated before applying the operation
     * @param correlation the correlation identifier for tracing the request
     */
    public AuditContext(UUID actorUserId, String actorRole, UUID village, UUID request, String correlation)
    {
        this(actorUserId, StaffRole.valueOf(actorRole), null, village, request, correlation);
    }

    /**
     * Creates audit context for a system-initiated action.
     *
     * @param subjectUserId the subject user ID ID
     * @param correlation the correlation identifier for tracing the request
     * @return the resulting audit context
     */
    public static AuditContext system(UUID subjectUserId, String correlation)
    {
        return new AuditContext(null, null, subjectUserId, null, null, correlation);
    }

    /**
     * Creates audit context for an authenticated staff action.
     *
     * @param userId the target staff account ID
     * @param role the role supplied to this operation
     * @param correlation the correlation identifier for tracing the request
     * @return the resulting audit context
     */
    public static AuditContext staff(UUID userId, StaffRole role, String correlation)
    {
        return new AuditContext(userId, role, userId, null, null, correlation);
    }
}
