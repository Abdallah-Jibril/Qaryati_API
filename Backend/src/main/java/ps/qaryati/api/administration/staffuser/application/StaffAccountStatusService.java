package ps.qaryati.api.administration.staffuser.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.util.Map;
import java.util.UUID;

@Service
public class StaffAccountStatusService
{
    private final StaffUserRepository staffUserRepository;
    private final AuditLogWriter auditLogWriter;

    public StaffAccountStatusService(
            StaffUserRepository staffUserRepository,
            AuditLogWriter auditLogWriter
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.auditLogWriter = auditLogWriter;
    }

    @Transactional
    public StaffUserDetailsResponse updateStatus(
            UUID adminId,
            UUID userId,
            AccountStatus status,
            String correlationId
    )
    {
        StaffUser staffUser = staffUserRepository.findLockedById(userId)
                .orElseThrow(StaffUserNotFoundException::new);

        if (staffUser.getRole() == StaffRole.ADMIN)
        {
            throw new StaffAccountStatusConflictException();
        }

        AccountStatus previousStatus = staffUser.getAccountStatus();
        if (staffUser.changeAccountStatus(status))
        {
            auditLogWriter.write(
                    new AuditContext(adminId, StaffRole.ADMIN, userId, null, null, correlationId),
                    new AuditEvent("STAFF_STATUS_CHANGED", "STAFF_USER", userId, "STATUS_CHANGED"),
                    Map.of("status", previousStatus),
                    Map.of("status", status)
            );
        }

        return StaffUserMapper.toDetails(staffUser);
    }
}
