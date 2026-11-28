package ps.qaryati.api.audit.api;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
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

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/v1/audit-logs", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuditLogController
{
    private static final String EXPORT_PATH = "/export";
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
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
            @Valid @ModelAttribute AuditLogSearchRequest.Pagination pagination,
            @AuthenticationPrincipal Jwt jwt
    )
    {
        UUID userId = UUID.fromString(jwt.getSubject());
        StaffRole role = StaffRole.valueOf(jwt.getClaimAsString("role"));
        Page<AuditLogEntry> page = auditLogs.list(userId, role, request,
                PageRequest.of(pagination.page(), pagination.size()));

        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", pageLink(request, page.getNumber(), page.getSize()));
        if (page.hasPrevious())
        {
            links.put("prev", pageLink(request, page.getNumber() - 1, page.getSize()));
        }
        if (page.hasNext() && page.getNumber() < AuditLogSearchRequest.Pagination.MAX_PAGE)
        {
            links.put("next", pageLink(request, page.getNumber() + 1, page.getSize()));
        }
        String exportHref = withFilters(UriComponentsBuilder.fromPath(AUDIT_LOGS_PATH).path(EXPORT_PATH)
                .queryParam("format", AuditLogSearchRequest.ExportOptions.FORMAT), request).build().toUriString();
        links.put("export", new ApiLink(exportHref, "GET"));

        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new AuditLogPageResponse(
                page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(), links
        ));
    }

    @GetMapping(value = EXPORT_PATH, produces = XLSX)
    public ResponseEntity<byte[]> export(
            @Valid @ModelAttribute AuditLogSearchRequest request,
            @Valid @ModelAttribute AuditLogSearchRequest.ExportOptions options,
            @AuthenticationPrincipal Jwt jwt
    ) throws IOException
    {
        UUID userId = UUID.fromString(jwt.getSubject());
        StaffRole role = StaffRole.valueOf(jwt.getClaimAsString("role"));
        List<AuditLogEntry> entries = auditLogs.export(userId, role, request);
        String listHref = withFilters(UriComponentsBuilder.fromPath(AUDIT_LOGS_PATH), request).build().toUriString();
        String attachment = ContentDisposition.attachment()
                .filename("qaryati-audit-logs." + options.format()).build().toString();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(XLSX))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment)
                .header(HttpHeaders.LINK, "<" + listHref + ">; rel=\"alternate\"; type=\"application/json\"")
                .body(AuditLogWorkbook.encode(entries));
    }

    private ApiLink pageLink(AuditLogSearchRequest request, int page, int size)
    {
        String href = withFilters(UriComponentsBuilder.fromPath(AUDIT_LOGS_PATH), request)
                .queryParam("page", page)
                .queryParam("size", size)
                .build().toUriString();
        return new ApiLink(href, "GET");
    }

    private UriComponentsBuilder withFilters(UriComponentsBuilder uri, AuditLogSearchRequest request)
    {
        return uri
                .queryParamIfPresent("action", Optional.ofNullable(request.action()))
                .queryParamIfPresent("villageId", Optional.ofNullable(request.villageId()))
                .queryParamIfPresent("from", Optional.ofNullable(request.from()))
                .queryParamIfPresent("to", Optional.ofNullable(request.to()))
                .queryParamIfPresent("actorId", Optional.ofNullable(request.actorId()))
                .queryParamIfPresent("role", Optional.ofNullable(request.role()));
    }
}
