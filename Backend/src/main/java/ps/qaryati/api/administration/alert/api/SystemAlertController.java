package ps.qaryati.api.administration.alert.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.administration.alert.api.dto.SystemAlertPageResponse;
import ps.qaryati.api.administration.alert.api.dto.SystemAlertSearchRequest;
import ps.qaryati.api.administration.alert.api.dto.SystemAlertStatusResponse;
import ps.qaryati.api.administration.alert.api.dto.UpdateSystemAlertStatusRequest;
import ps.qaryati.api.administration.alert.application.SystemAlertService;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Lists system alerts and records administrator decisions about their status. */
@RestController
@RequestMapping(value = "/api/v1/admin/alerts", produces = MediaType.APPLICATION_JSON_VALUE)
public class SystemAlertController
{
    private static final String ALERTS_PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), SystemAlertController.class)
            .build().toUriString();

    private final SystemAlertService alerts;

    /**
     * Creates a system alert controller with its required collaborators or values.
     *
     * @param alerts the system alert service used by this component
     */
    public SystemAlertController(SystemAlertService alerts)
    {
        this.alerts = alerts;
    }

    /**
     * Applies an administrator’s alert decision and returns the current alert state.
     *
     * @param alertId the system alert ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
    @PatchMapping(value = "/{alertId}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SystemAlertStatusResponse> updateStatus(
            @PathVariable UUID alertId,
            @Valid @RequestBody UpdateSystemAlertStatusRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        SystemAlertStatusResponse response = alerts.updateStatus(UUID.fromString(jwt.getSubject()), alertId, request,
                CorrelationIdFilter.getCorrelationId(servletRequest), ALERTS_PATH);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    }

    /**
     * Lists system alerts using the administrator’s type, status, and pagination filters.
     *
     * @param request the request values validated before applying the operation
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping
    public ResponseEntity<SystemAlertPageResponse> list(@Valid @ModelAttribute SystemAlertSearchRequest request)
    {
        Page<SystemAlertPageResponse.Item> page = alerts.list(request, ALERTS_PATH);
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", pageLink(request, page.getNumber()));
        if (page.hasPrevious())
        {
            links.put("prev", pageLink(request, page.getNumber() - 1));
        }
        if (page.hasNext())
        {
            links.put("next", pageLink(request, page.getNumber() + 1));
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new SystemAlertPageResponse(
                        page.getContent(), page.getNumber(), page.getSize(),
                        page.getTotalElements(), page.getTotalPages(), links
                ));
    }

    /**
     * Builds the page link used by the system alert response.
     *
     * @param request the request values validated before applying the operation
     * @param page the zero-based page index
     * @return the applicable relative navigation link or links
     */
    private ApiLink pageLink(SystemAlertSearchRequest request, int page)
    {
        String href = UriComponentsBuilder.fromPath(ALERTS_PATH)
                .queryParamIfPresent("type", Optional.ofNullable(request.type()))
                .queryParamIfPresent("status", Optional.ofNullable(request.status()))
                .queryParamIfPresent("userId", Optional.ofNullable(request.userId()))
                .queryParam("page", page)
                .queryParam("size", request.size())
                .build().toUriString();
        return new ApiLink(href, "GET");
    }
}
