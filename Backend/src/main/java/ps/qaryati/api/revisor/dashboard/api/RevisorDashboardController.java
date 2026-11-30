package ps.qaryati.api.revisor.dashboard.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.revisor.dashboard.api.dto.RevisorDashboardResponse;
import ps.qaryati.api.revisor.dashboard.application.RevisorDashboardService;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/** Returns workload counters and navigation for the authenticated Revisor. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/revisor/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
public class RevisorDashboardController
{
    private static final Map<String, ApiLink> LINKS = Map.of(
            "self", new ApiLink("/api/v1/revisor/dashboard", "GET"),
            "assignedReviewRequests", new ApiLink("/api/v1/revisor/review-requests", "GET"),
            "pendingCitationAssessments", new ApiLink("/api/v1/revisor/source-citations?status=PENDING", "GET"),
            "pendingVisitorCorrections",
            new ApiLink("/api/v1/revisor/visitor-correction-suggestions?status=SUBMITTED", "GET"),
            "auditLogSavedViews", new ApiLink("/api/v1/revisor/audit-log-saved-views", "GET"));

    private final RevisorDashboardService dashboard;

    /**
     * Returns current workload counters scoped to the authenticated Revisor.
     *
     * @param jwt authenticated staff token
     * @return the Revisor dashboard
     */
    @GetMapping
    public ResponseEntity<RevisorDashboardResponse> getDashboard(@AuthenticationPrincipal Jwt jwt)
    {
        var counts = dashboard.summary(UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new RevisorDashboardResponse(
                counts.assignedReviewRequests(), counts.pendingCitationAssessments(), counts.unresolvedConflicts(),
                counts.pendingVisitorCorrections(), LINKS));
    }
}
