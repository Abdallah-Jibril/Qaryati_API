package ps.qaryati.api.security.authentication.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/**
 * API representation of password reset requested.
 *
 * @param message the message supplied to this operation
 */
public record PasswordResetRequestedResponse(String message)
{
    /**
     * Builds navigation links for the password reset requested response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("confirm", new ApiLink("/api/v1/auth/password-reset/confirm", "POST"));
    }
}
