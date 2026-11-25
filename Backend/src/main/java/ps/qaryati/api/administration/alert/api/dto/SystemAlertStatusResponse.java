package ps.qaryati.api.administration.alert.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SystemAlertStatusResponse(
        UUID id,
        UUID userId,
        SystemAlert.Status previousStatus,
        SystemAlert.Status status,
        UUID reviewedByAdminId,
        Instant reviewedAt,
        Instant closedAt,
        SystemAlert.ResolutionAction resolutionAction,
        String resolutionNote,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
