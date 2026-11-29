package ps.qaryati.api.administration.staffuser.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserUpdatedResponse;
import ps.qaryati.api.administration.staffuser.api.dto.UpdateStaffUserRequest;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Applies the workflow rules for staff user profile. */
@Service
public class StaffUserProfileService
{
    private final StaffUserRepository staffUsers;
    private final PasswordResetCodeRepository resetCodes;
    private final AuditLogWriter auditLogWriter;

    /**
     * Creates a staff user profile service with its required collaborators or values.
     *
     * @param staffUsers the staff user repository used by this component
     * @param resetCodes the password reset code repository used by this component
     * @param auditLogWriter the audit log writer used by this component
     */
    public StaffUserProfileService(
            StaffUserRepository staffUsers,
            PasswordResetCodeRepository resetCodes,
            AuditLogWriter auditLogWriter
    )
    {
        this.staffUsers = staffUsers;
        this.resetCodes = resetCodes;
        this.auditLogWriter = auditLogWriter;
    }

    /**
     * Updates the profile with the supplied values.
     *
     * @param adminId the administrator who initiated the operation
     * @param userId the target staff account ID
     * @param request the request values validated before applying the operation
     * @param correlationId the correlation identifier for tracing the request
     * @return the resulting staff user updated response
     */
    @Transactional
    public StaffUserUpdatedResponse updateProfile(
            UUID adminId,
            UUID userId,
            UpdateStaffUserRequest request,
            String correlationId
    )
    {
        StaffUser staffUser = staffUsers.findLockedById(userId)
                .orElseThrow(StaffUserNotFoundException::new);

        String previousName = staffUser.getFullName();
        String previousEmail = staffUser.getEmail();
        staffUser.updateProfile(request.fullName(), request.email());

        Map<String, String> before = new LinkedHashMap<>();
        Map<String, String> after = new LinkedHashMap<>();
        if (!previousName.equals(staffUser.getFullName()))
        {
            before.put("fullName", previousName);
            after.put("fullName", staffUser.getFullName());
        }
        if (!previousEmail.equals(staffUser.getEmail()))
        {
            before.put("email", previousEmail);
            after.put("email", staffUser.getEmail());
            resetCodes.findByUserIdAndStatus(userId, PasswordResetCodeStatus.ACTIVE)
                    .ifPresent(code -> code.revoke(Instant.now()));
        }
        if (!after.isEmpty())
        {
            auditLogWriter.write(
                    new AuditContext(adminId, StaffRole.ADMIN, userId, null, null, correlationId),
                    new AuditEvent("STAFF_USER_UPDATED", "STAFF_USER", userId, "PROFILE_UPDATED"),
                    before,
                    after
            );
        }

        return new StaffUserUpdatedResponse(userId, staffUser.getFullName(), staffUser.getEmail());
    }
}
