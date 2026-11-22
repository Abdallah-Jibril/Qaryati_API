package ps.qaryati.api.administration.staffuser.api;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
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
import ps.qaryati.api.administration.staffuser.application.StaffUserCommandService;
import ps.qaryati.api.administration.staffuser.application.StaffUserQueryService;
import ps.qaryati.api.shared.web.ApiLink;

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

    public StaffUserController(
            StaffUserQueryService staffUserQueryService,
            StaffUserCommandService staffUserCommandService
    )
    {
        this.staffUserQueryService = staffUserQueryService;
        this.staffUserCommandService = staffUserCommandService;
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
            @AuthenticationPrincipal Jwt jwt
    )
    {
        UUID adminId = UUID.fromString(jwt.getSubject());

        StaffUserCreatedResponse response =
                staffUserCommandService.createStaffUser(adminId, request);

        URI location = URI.create("/api/v1/admin/users/" + response.id());

        return ResponseEntity.created(location).body(response);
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