package ps.qaryati.api.admin.dashboard.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/**
 * API representation of admin dashboard.
 *
 * @param pendingNewVillageSuggestions the pending new village suggestions supplied to this operation
 * @param openSystemAlerts the open system alerts supplied to this operation
 * @param publishedVillages the number of published villages
 * @param activeStaff the number of staff accounts with active status
 * @param links the links supplied to this operation
 */
public record AdminDashboardResponse(
        long pendingNewVillageSuggestions,
        long openSystemAlerts,
        long publishedVillages,
        long activeStaff,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
