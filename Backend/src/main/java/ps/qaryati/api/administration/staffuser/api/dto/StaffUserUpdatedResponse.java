package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

public record StaffUserUpdatedResponse(
        UUID id,
        String fullName,
        String email
)
{
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of(
                "self", new ApiLink("/api/v1/admin/users/" + id, "GET"),
                "staffUsers", new ApiLink("/api/v1/admin/users", "GET")
        );
    }
}
