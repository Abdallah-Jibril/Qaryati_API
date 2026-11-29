package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/**
 * API representation of staff user summary.
 *
 * @param id the identifier of the requested record
 * @param fullName the full name supplied to this operation
 * @param role the role supplied to this operation
 * @param status the status used for validation or filtering
 */
public record StaffUserSummaryResponse(
        UUID id,
        String fullName,
        StaffRole role,
        AccountStatus status
)
{
    /**
     * Builds navigation links for the staff user summary response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("self", new ApiLink("/api/v1/admin/users/" + id, "GET"));
    }
}
