package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

public record StaffUserRoleResponse(
        UUID userId,
        StaffRole previousRole,
        StaffRole currentRole
)
{
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of(
                "self", new ApiLink("/api/v1/admin/users/" + userId, "GET"),
                "staffUsers", new ApiLink("/api/v1/admin/users", "GET")
        );
    }
}
