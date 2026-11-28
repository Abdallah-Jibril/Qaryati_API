package ps.qaryati.api.administration.dashboard.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

public record AdminDashboardResponse(
        long pendingNewVillageSuggestions,
        long openSystemAlerts,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
