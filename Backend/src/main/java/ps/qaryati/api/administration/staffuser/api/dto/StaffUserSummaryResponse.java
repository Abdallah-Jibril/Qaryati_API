package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

public record StaffUserSummaryResponse(
        UUID id,
        String fullName,
        StaffRole role,
        AccountStatus status
)
{
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("self", new ApiLink("/api/v1/admin/users/" + id, "GET"));
    }
}
