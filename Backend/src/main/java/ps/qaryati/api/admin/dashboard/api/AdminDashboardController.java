package ps.qaryati.api.admin.dashboard.api;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.admin.systemalert.api.SystemAlertController;
import ps.qaryati.api.admin.systemalert.domain.SystemAlert;
import ps.qaryati.api.admin.dashboard.api.dto.AdminDashboardResponse;
import ps.qaryati.api.admin.dashboard.application.AdminDashboardService;
import ps.qaryati.api.admin.villagesuggestion.api.NewVillageSuggestionController;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

/** Returns the administrator's activity counters with links to the corresponding filtered queues. */
@RestController
@RequestMapping(value = "/api/v1/admin/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
public class AdminDashboardController
{
    private static final Map<String, ApiLink> LINKS = Map.of(
            "self", getLink(route(AdminDashboardController.class)),
            "pendingNewVillageSuggestions", getLink(route(NewVillageSuggestionController.class)
                    .queryParam("status", SuggestionStatus.SUBMITTED)),
            "openSystemAlerts", getLink(route(SystemAlertController.class)
                    .queryParam("status", SystemAlert.Status.OPEN))
    );

    private final AdminDashboardService dashboard;

    /**
     * Creates an admin dashboard controller with its required collaborators or values.
     *
     * @param dashboard the admin dashboard service used by this component
     */
    public AdminDashboardController(AdminDashboardService dashboard)
    {
        this.dashboard = dashboard;
    }

    /**
     * Returns dashboard counters and links to filtered lists for the administrator.
     *
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping
    public ResponseEntity<AdminDashboardResponse> getDashboard()
    {
        AdminDashboardService.Summary summary = dashboard.getSummary();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new AdminDashboardResponse(
                        summary.pendingNewVillageSuggestions(), summary.openSystemAlerts(),
                        summary.publishedVillages(), summary.activeStaff(), LINKS
                ));
    }

    /**
     * Builds the route used by the admin dashboard response.
     *
     * @param controller the controller supplied to this operation
     * @return the resulting uri components builder
     */
    private static UriComponentsBuilder route(Class<?> controller)
    {
        return MvcUriComponentsBuilder.fromController(UriComponentsBuilder.newInstance(), controller);
    }

    /**
     * Returns the link for the admin dashboard.
     *
     * @param route the uri components builder used by this component
     * @return the applicable relative navigation link or links
     */
    private static ApiLink getLink(UriComponentsBuilder route)
    {
        return new ApiLink(route.build().toUriString(), "GET");
    }
}
