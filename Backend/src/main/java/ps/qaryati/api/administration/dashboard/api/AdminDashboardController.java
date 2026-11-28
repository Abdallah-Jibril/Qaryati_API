package ps.qaryati.api.administration.dashboard.api;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.administration.alert.api.SystemAlertController;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.administration.dashboard.api.dto.AdminDashboardResponse;
import ps.qaryati.api.administration.dashboard.application.AdminDashboardService;
import ps.qaryati.api.administration.villagesuggestion.api.NewVillageSuggestionController;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;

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

    public AdminDashboardController(AdminDashboardService dashboard)
    {
        this.dashboard = dashboard;
    }

    @GetMapping
    public ResponseEntity<AdminDashboardResponse> getDashboard()
    {
        AdminDashboardService.Summary summary = dashboard.getSummary();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new AdminDashboardResponse(
                        summary.pendingNewVillageSuggestions(), summary.openSystemAlerts(), LINKS
                ));
    }

    private static UriComponentsBuilder route(Class<?> controller)
    {
        return MvcUriComponentsBuilder.fromController(UriComponentsBuilder.newInstance(), controller);
    }

    private static ApiLink getLink(UriComponentsBuilder route)
    {
        return new ApiLink(route.build().toUriString(), "GET");
    }
}
