package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/**
 * API representation of staff user role.
 *
 * @param userId the target staff account ID
 * @param previousRole the previous role supplied to this operation
 * @param currentRole the current role supplied to this operation
 */
public record StaffUserRoleResponse(
        UUID userId,
        StaffRole previousRole,
        StaffRole currentRole
)
{
    /**
     * Builds navigation links for the staff user role response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of(
                "self", new ApiLink("/api/v1/admin/users/" + userId, "GET"),
                "staffUsers", new ApiLink("/api/v1/admin/users", "GET")
        );
    }
}
