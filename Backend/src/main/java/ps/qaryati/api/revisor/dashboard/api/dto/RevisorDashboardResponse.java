package ps.qaryati.api.revisor.dashboard.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/** Current workload visible to the authenticated Revisor. */
public record RevisorDashboardResponse(
        long assignedReviewRequests,
        long pendingCitationAssessments,
        long unresolvedConflicts,
        long pendingVisitorCorrections,
        @JsonProperty("_links") Map<String, ApiLink> links)
{
}
