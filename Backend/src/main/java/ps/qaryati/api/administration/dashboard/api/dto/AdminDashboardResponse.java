package ps.qaryati.api.administration.dashboard.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/**
 * API representation of admin dashboard.
 *
 * @param pendingNewVillageSuggestions the pending new village suggestions supplied to this operation
 * @param openSystemAlerts the open system alerts supplied to this operation
 * @param links the links supplied to this operation
 */
public record AdminDashboardResponse(
        long pendingNewVillageSuggestions,
        long openSystemAlerts,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
