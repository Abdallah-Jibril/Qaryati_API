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

@Service
public class StaffAccountUnlockService
{
    private final StaffUserRepository staffUsers;
    private final AuditLogWriter auditLogWriter;

    public StaffAccountUnlockService(StaffUserRepository staffUsers, AuditLogWriter auditLogWriter)
    {
        this.staffUsers = staffUsers;
        this.auditLogWriter = auditLogWriter;
    }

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
