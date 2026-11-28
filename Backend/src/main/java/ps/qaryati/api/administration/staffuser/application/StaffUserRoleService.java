package ps.qaryati.api.administration.staffuser.application;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserRoleResponse;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editorial.contentrequest.infrastructure.ReviewCycleRepository;
import ps.qaryati.api.editorial.contentrequest.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StaffUserRoleService
{
    private final StaffUserRepository staffUsers;
    private final VillageContentRequestRepository contentRequests;
    private final ReviewCycleRepository reviewCycles;
    private final AuditLogWriter auditLogWriter;

    @Transactional
    public StaffUserRoleResponse updateRole(
            UUID adminId, long tokenVersion, UUID userId, StaffRole newRole, String correlationId
    )
    {
        // Serialize role changes before taking the target account lock.
        Map<UUID, Long> activeAdmins = staffUsers.findAllByRoleOrderById(StaffRole.ADMIN).stream()
                .filter(StaffUser::isActive)
                .collect(Collectors.toMap(StaffUser::getId, StaffUser::getTokenVersion));
        if (!Objects.equals(activeAdmins.get(adminId), tokenVersion))
        {
            throw new AccessDeniedException("An active administrator is required.");
        }

        StaffUser staffUser = staffUsers.findLockedById(userId)
                .orElseThrow(StaffUserNotFoundException::new);
        StaffRole previousRole = staffUser.getRole();
        if (previousRole == newRole)
        {
            return new StaffUserRoleResponse(userId, previousRole, newRole);
        }

        if (activeAdmins.keySet().equals(Set.of(userId)))
        {
            throw StaffRoleChangeConflictException.lastAdmin();
        }
        if (contentRequests.existsByAssignedEditorIdAndStatusIn(userId, List.of("DRAFT", "PENDING_REVIEW"))
                || reviewCycles.existsByReviewerIdAndStatus(userId, "IN_REVIEW"))
        {
            throw StaffRoleChangeConflictException.openWork();
        }

        staffUser.changeRole(newRole);
        auditLogWriter.write(
                new AuditContext(adminId, StaffRole.ADMIN, userId, null, null, correlationId),
                new AuditEvent("STAFF_ROLE_CHANGED", "STAFF_USER", userId, "ROLE_CHANGED"),
                Map.of("role", previousRole),
                Map.of("role", newRole)
        );
        return new StaffUserRoleResponse(userId, previousRole, newRole);
    }
}
