package ps.qaryati.api.audit.api;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.audit.api.dto.AuditLogPageResponse;
import ps.qaryati.api.audit.api.dto.AuditLogSearchRequest;
import ps.qaryati.api.audit.application.AuditLogQueryService;
import ps.qaryati.api.audit.domain.AuditLogEntry;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/v1/audit-logs", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuditLogController
{
    private static final String AUDIT_LOGS_PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), AuditLogController.class)
            .build().toUriString();

    private final AuditLogQueryService auditLogs;

    public AuditLogController(AuditLogQueryService auditLogs)
    {
        this.auditLogs = auditLogs;
    }

    @GetMapping
    public ResponseEntity<AuditLogPageResponse> list(
            @Valid @ModelAttribute AuditLogSearchRequest request,
            @AuthenticationPrincipal Jwt jwt
    )
    {
        UUID userId = UUID.fromString(jwt.getSubject());
        StaffRole role = StaffRole.valueOf(jwt.getClaimAsString("role"));
        Page<AuditLogEntry> page = auditLogs.list(userId, role, request);

        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", pageLink(request, page.getNumber()));
        if (page.hasPrevious())
        {
            links.put("prev", pageLink(request, page.getNumber() - 1));
        }
        if (page.hasNext() && page.getNumber() < AuditLogSearchRequest.MAX_PAGE)
        {
            links.put("next", pageLink(request, page.getNumber() + 1));
        }

        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new AuditLogPageResponse(
                page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(), links
        ));
    }

    private ApiLink pageLink(AuditLogSearchRequest request, int page)
    {
        String href = UriComponentsBuilder.fromPath(AUDIT_LOGS_PATH)
                .queryParamIfPresent("action", Optional.ofNullable(request.action()))
                .queryParamIfPresent("villageId", Optional.ofNullable(request.villageId()))
                .queryParamIfPresent("from", Optional.ofNullable(request.from()))
                .queryParamIfPresent("to", Optional.ofNullable(request.to()))
                .queryParamIfPresent("actorId", Optional.ofNullable(request.actorId()))
                .queryParamIfPresent("role", Optional.ofNullable(request.role()))
                .queryParam("page", page)
                .queryParam("size", request.size())
                .build().toUriString();
        return new ApiLink(href, "GET");
    }
}
