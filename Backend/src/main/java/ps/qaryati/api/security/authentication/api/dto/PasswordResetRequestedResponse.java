package ps.qaryati.api.security.authentication.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

public record PasswordResetRequestedResponse(String message)
{
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return Map.of("confirm", new ApiLink("/api/v1/auth/password-reset/confirm", "POST"));
    }
}
