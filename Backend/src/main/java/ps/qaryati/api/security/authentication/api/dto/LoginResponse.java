package ps.qaryati.api.security.authentication.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/**
 * Access token and role returned after successful staff authentication.
 *
 * @param accessToken the access token supplied to this operation
 * @param role the role supplied to this operation
 * @param expiresIn the expires in supplied to this operation
 */
public record LoginResponse(
        String accessToken,
        StaffRole role,
        long expiresIn
)
{
    /**
     * Builds navigation links for the login response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        if (role == StaffRole.ADMIN)
        {
            return Map.of("staffUsers", new ApiLink("/api/v1/admin/users", "GET"));
        }
        return Map.of("governorates", new ApiLink("/api/v1/geography/governorates", "GET"));
    }
}
