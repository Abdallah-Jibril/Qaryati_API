package ps.qaryati.api.security.authentication.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

public record LoginResponse(
        String accessToken,
        StaffRole role,
        long expiresIn
)
{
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
