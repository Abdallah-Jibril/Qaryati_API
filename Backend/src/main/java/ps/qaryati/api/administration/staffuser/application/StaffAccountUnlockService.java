package ps.qaryati.api.administration.staffuser.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.StaffAccountUnlockResponse;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.util.Map;
import java.util.UUID;

/** Applies the workflow rules for staff account unlock. */
@Service
public class StaffAccountUnlockService
{
    private final StaffUserRepository staffUsers;
    private final AuditLogWriter auditLogWriter;

    /**
     * Creates a staff account unlock service with its required collaborators or values.
     *
     * @param staffUsers the staff user repository used by this component
     * @param auditLogWriter the audit log writer used by this component
     */
    public StaffAccountUnlockService(StaffUserRepository staffUsers, AuditLogWriter auditLogWriter)
    {
        this.staffUsers = staffUsers;
        this.auditLogWriter = auditLogWriter;
    }

    /**
     * Unlocks the staff account and records the administrator’s action in the audit history.
     *
     * @param adminId the administrator who initiated the operation
     * @param userId the target staff account ID
     * @param reason the reason recorded for the action
     * @param correlationId the correlation identifier for tracing the request
     * @return the resulting staff account unlock response
     */
    @Transactional
    public StaffAccountUnlockResponse unlock(UUID adminId, UUID userId, String reason, String correlationId)
    {
        StaffUser user = staffUsers.findLockedById(userId)
                .orElseThrow(StaffUserNotFoundException::new);

        if (!user.isLocked())
        {
            throw new StaffAccountNotLockedException();
        }

        var before = Map.of(
                "locked", user.isLocked(),
                "failedLoginAttempts", user.getFailedLoginAttempts(),
                "lockedAt", user.getLockedAt()
        );
        user.clearSecurityLock();
        var after = Map.of(
                "locked", user.isLocked(),
                "failedLoginAttempts", user.getFailedLoginAttempts(),
                "reason", reason.strip()
        );

        auditLogWriter.write(
                new AuditContext(adminId, StaffRole.ADMIN, userId, null, null, correlationId),
                new AuditEvent("STAFF_ACCOUNT_UNLOCKED", "STAFF_USER", userId, "ACCOUNT_UNLOCKED"),
                before,
                after
        );
        return new StaffAccountUnlockResponse(userId, user.isLocked(), user.getFailedLoginAttempts());
    }
}
