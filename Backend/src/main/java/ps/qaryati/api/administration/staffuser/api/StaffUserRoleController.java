package ps.qaryati.api.administration.staffuser.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserRoleResponse;
import ps.qaryati.api.administration.staffuser.api.dto.UpdateStaffUserRoleRequest;
import ps.qaryati.api.administration.staffuser.application.StaffUserRoleService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

@RestController
@RequestMapping(
        value = "/api/v1/admin/users/{userId}/role",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class StaffUserRoleController
{
    private final StaffUserRoleService staffUserRoleService;

    public StaffUserRoleController(StaffUserRoleService staffUserRoleService)
    {
        this.staffUserRoleService = staffUserRoleService;
    }

    @PatchMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StaffUserRoleResponse> updateStaffUserRole(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateStaffUserRoleRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        Number tokenVersion = jwt.getClaim("tokenVersion");
        StaffUserRoleResponse response = staffUserRoleService.updateRole(
                UUID.fromString(jwt.getSubject()),
                tokenVersion.longValue(),
                userId,
                StaffRole.valueOf(request.role()),
                CorrelationIdFilter.getCorrelationId(servletRequest)
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
}
