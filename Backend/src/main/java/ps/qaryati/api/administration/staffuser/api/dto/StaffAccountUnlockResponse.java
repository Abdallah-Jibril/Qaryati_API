package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/**
 * API representation of staff account unlock.
 *
 * @param userId the target staff account ID
 * @param locked the locked supplied to this operation
 * @param failedLoginAttempts the failed login attempts supplied to this operation
 */
public record StaffAccountUnlockResponse(
        UUID userId,
        boolean locked,
        int failedLoginAttempts
)
{
    /**
     * Builds navigation links for the staff account unlock response.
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
