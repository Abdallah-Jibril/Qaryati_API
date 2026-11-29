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

/** Provides administrator-only staff lookup, account creation, profile changes, and status transitions. */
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

    /**
     * Creates a staff user controller with its required collaborators or values.
     *
     * @param staffUserQueryService the staff user query service used by this component
     * @param staffUserCommandService the staff user command service used by this component
     * @param staffAccountStatusService the staff account status service used by this component
     * @param staffUserProfileService the staff user profile service used by this component
     */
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

    /**
     * Returns a filtered and paginated list of staff accounts for an administrator.
     *
     * @param request the request values validated before applying the operation
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping
    public ResponseEntity<StaffUserPageResponse> listStaffUsers(
            @Valid @ModelAttribute StaffUserSearchRequest request
    )
    {
        StaffUserPageResponse response =
                staffUserQueryService.searchStaffUsers(request);

        return ResponseEntity.ok(response.withLinks(pageLinks(request, response)));
    }

    /**
     * Returns the administrator view of a staff account identified by UUID.
     *
     * @param userId the target staff account ID
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping("/{userId}")
    public ResponseEntity<StaffUserDetailsResponse> getStaffUserDetails(
            @PathVariable UUID userId
    )
    {
        StaffUserDetailsResponse response =
                staffUserQueryService.getStaffUserDetails(userId);

        return ResponseEntity.ok(response);
    }

    /**
     * Creates a staff account and queues delivery of a password setup code.
     *
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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

    /**
     * Applies a partial profile update to the target staff account.
     *
     * @param userId the target staff account ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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

    /**
     * Changes the staff account’s administrative status and returns its current details.
     *
     * @param userId the target staff account ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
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

    /**
     * Builds navigation links for the staff user response.
     *
     * @param request the request values validated before applying the operation
     * @param response the HTTP response to populate
     * @return the applicable relative navigation link or links
     */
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

    /**
     * Builds the page link used by the staff user response.
     *
     * @param request the request values validated before applying the operation
     * @param page the zero-based page index
     * @return the applicable relative navigation link or links
     */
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
