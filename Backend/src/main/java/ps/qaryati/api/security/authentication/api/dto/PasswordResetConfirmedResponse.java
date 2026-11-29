package ps.qaryati.api.security.authentication.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/**
 * API representation of password reset confirmed.
 *
 * @param message the message supplied to this operation
 */
public record PasswordResetConfirmedResponse(
        String message
)
{
    /**
     * Builds navigation links for the password reset confirmed response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("login", new ApiLink("/api/v1/auth/login", "POST"));
    }
}
