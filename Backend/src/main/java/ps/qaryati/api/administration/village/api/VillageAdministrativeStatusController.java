package ps.qaryati.api.administration.village.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.administration.village.api.dto.UpdateVillageAdministrativeStatusRequest;
import ps.qaryati.api.administration.village.api.dto.VillageAdministrativeStatusResponse;
import ps.qaryati.api.administration.village.application.VillageAdministrativeStatusService;
import ps.qaryati.api.geography.village.api.VillageController;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Lets an administrator archive a village or restore its prior administrative status. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/admin/villages", produces = MediaType.APPLICATION_JSON_VALUE)
public class VillageAdministrativeStatusController
{
    private static final String STATUS_PATH = "/{villageId}/administrative-status";
    private static final String PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), VillageAdministrativeStatusController.class)
            .build().toUriString();

    private final VillageAdministrativeStatusService statuses;

    /**
     * Archives the village or restores its prior public or draft state.
     *
     * @param villageId the village ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
    @PatchMapping(value = STATUS_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VillageAdministrativeStatusResponse> update(
            @PathVariable UUID villageId,
            @Valid @RequestBody UpdateVillageAdministrativeStatusRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        var change = statuses.update(UUID.fromString(jwt.getSubject()), villageId, request,
                CorrelationIdFilter.getCorrelationId(servletRequest));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new VillageAdministrativeStatusResponse(villageId, change.previousStatus(), change.currentStatus(),
                        links(villageId, change.currentStatus())));
    }

    /**
     * Builds navigation links for the village administrative status response.
     *
     * @param villageId the village ID
     * @param status the status used for validation or filtering
     * @return the applicable relative navigation link or links
     */
    private Map<String, ApiLink> links(UUID villageId, AdministrativeStatus status)
    {
        Map<String, ApiLink> links = new LinkedHashMap<>();
        String self = UriComponentsBuilder.fromPath(PATH).path(STATUS_PATH).buildAndExpand(villageId).toUriString();
        links.put("self", new ApiLink(self, "PATCH"));
        if (status == AdministrativeStatus.PUBLISHED)
        {
            String village = MvcUriComponentsBuilder.fromController(UriComponentsBuilder.newInstance(), VillageController.class)
                    .pathSegment(villageId.toString()).build().toUriString();
            links.put("publicVillage", new ApiLink(village, "GET"));
        }
        return links;
    }
}
