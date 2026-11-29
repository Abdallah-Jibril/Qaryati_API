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

/** Applies the workflow rules for staff account status. */
@Service
public class StaffAccountStatusService
{
    private final StaffUserRepository staffUserRepository;
    private final AuditLogWriter auditLogWriter;

    /**
     * Creates a staff account status service with its required collaborators or values.
     *
     * @param staffUserRepository the staff user repository used by this component
     * @param auditLogWriter the audit log writer used by this component
     */
    public StaffAccountStatusService(
            StaffUserRepository staffUserRepository,
            AuditLogWriter auditLogWriter
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.auditLogWriter = auditLogWriter;
    }

    /**
     * Updates the status with the supplied values.
     *
     * @param adminId the administrator who initiated the operation
     * @param userId the target staff account ID
     * @param status the status used for validation or filtering
     * @param correlationId the correlation identifier for tracing the request
     * @return the resulting staff user details response
     */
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
