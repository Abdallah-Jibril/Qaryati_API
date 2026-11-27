package ps.qaryati.api.administration.staffuser.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.administration.staffuser.api.dto.CreateStaffUserRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserCreatedResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSearchRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserUpdatedResponse;
import ps.qaryati.api.administration.staffuser.api.dto.UpdateStaffAccountStatusRequest;
import ps.qaryati.api.administration.staffuser.api.dto.UpdateStaffUserRequest;
import ps.qaryati.api.administration.staffuser.application.StaffAccountStatusService;
import ps.qaryati.api.administration.staffuser.application.StaffUserCommandService;
import ps.qaryati.api.administration.staffuser.application.StaffUserProfileService;
import ps.qaryati.api.administration.staffuser.application.StaffUserQueryService;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping(
        value = "/api/v1/admin/users",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class StaffUserController
{
    private final StaffUserQueryService staffUserQueryService;
    private final StaffUserCommandService staffUserCommandService;
    private final StaffAccountStatusService staffAccountStatusService;
    private final StaffUserProfileService staffUserProfileService;

    public StaffUserController(
            StaffUserQueryService staffUserQueryService,
            StaffUserCommandService staffUserCommandService,
            StaffAccountStatusService staffAccountStatusService,
            StaffUserProfileService staffUserProfileService
    )
    {
        this.staffUserQueryService = staffUserQueryService;
        this.staffUserCommandService = staffUserCommandService;
        this.staffAccountStatusService = staffAccountStatusService;
        this.staffUserProfileService = staffUserProfileService;
    }

    @GetMapping
    public ResponseEntity<StaffUserPageResponse> listStaffUsers(
            @Valid @ModelAttribute StaffUserSearchRequest request
    )
    {
        StaffUserPageResponse response =
                staffUserQueryService.searchStaffUsers(request);

        return ResponseEntity.ok(response.withLinks(pageLinks(request, response)));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<StaffUserDetailsResponse> getStaffUserDetails(
            @PathVariable UUID userId
    )
    {
        StaffUserDetailsResponse response =
                staffUserQueryService.getStaffUserDetails(userId);

        return ResponseEntity.ok(response);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StaffUserCreatedResponse> createStaffUser(
            @Valid @RequestBody CreateStaffUserRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        UUID adminId = UUID.fromString(jwt.getSubject());

        StaffUserCreatedResponse response = staffUserCommandService.createStaffUser(
                adminId, request, CorrelationIdFilter.getCorrelationId(servletRequest)
        );

        URI location = URI.create("/api/v1/admin/users/" + response.id());

        return ResponseEntity.created(location).body(response);
    }

    @PatchMapping(value = "/{userId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StaffUserUpdatedResponse> updateStaffUser(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateStaffUserRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        StaffUserUpdatedResponse response = staffUserProfileService.updateProfile(
                UUID.fromString(jwt.getSubject()),
                userId,
                request,
                CorrelationIdFilter.getCorrelationId(servletRequest)
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PatchMapping(value = "/{userId}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<StaffUserDetailsResponse> updateStaffAccountStatus(
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateStaffAccountStatusRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        StaffUserDetailsResponse response = staffAccountStatusService.updateStatus(
                UUID.fromString(jwt.getSubject()),
                userId,
                AccountStatus.valueOf(request.status()),
                CorrelationIdFilter.getCorrelationId(servletRequest)
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    private Map<String, ApiLink> pageLinks(StaffUserSearchRequest request, StaffUserPageResponse response)
    {
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", pageLink(request, response.page()));
        if (response.page() > 0)
        {
            links.put("prev", pageLink(request, response.page() - 1));
        }
        if (response.page() < response.totalPages() - 1)
        {
            links.put("next", pageLink(request, response.page() + 1));
        }
        return links;
    }

    private ApiLink pageLink(StaffUserSearchRequest request, int page)
    {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/api/v1/admin/users")
                .queryParam("page", page)
                .queryParam("size", request.size());
        if (request.role() != null)
        {
            builder.queryParam("role", request.role());
        }
        if (request.status() != null)
        {
            builder.queryParam("status", request.status());
        }
        String href;
        if (request.search() == null)
        {
            href = builder.build().encode().toUriString();
        }
        else
        {
            href = builder.queryParam("search", "{search}")
                    .encode().buildAndExpand(request.search()).toUriString();
        }
        return new ApiLink(href, "GET");
    }
}
