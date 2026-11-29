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

/** Changes a staff member's role after the service checks account and assignment eligibility. */
@RestController
@RequestMapping(
        value = "/api/v1/admin/users/{userId}/role",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class StaffUserRoleController
{
    private final StaffUserRoleService staffUserRoleService;

    /**
     * Creates a staff user role controller with its required collaborators or values.
     *
     * @param staffUserRoleService the staff user role service used by this component
     */
    public StaffUserRoleController(StaffUserRoleService staffUserRoleService)
    {
        this.staffUserRoleService = staffUserRoleService;
    }

    /**
     * Changes a staff role after checking account eligibility and open assignments.
     *
     * @param userId the target staff account ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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
