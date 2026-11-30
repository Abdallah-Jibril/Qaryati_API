package ps.qaryati.api.audit.savedview.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewListResponse;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewResponse;
import ps.qaryati.api.audit.savedview.api.dto.SaveAuditLogViewRequest;
import ps.qaryati.api.audit.savedview.application.AuditLogSavedViewService;

import java.net.URI;
import java.util.UUID;

/** Exposes audit-log saved views owned by the authenticated Revisor. */
@RestController
@RequestMapping(value = "/api/v1/revisor/audit-log-saved-views", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class RevisorAuditLogSavedViewController
{
    private final AuditLogSavedViewService savedViews;

    @GetMapping
    public ResponseEntity<AuditLogSavedViewListResponse> list(@AuthenticationPrincipal Jwt jwt)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(savedViews.list(owner(jwt)));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuditLogSavedViewResponse> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SaveAuditLogViewRequest request)
    {
        var saved = savedViews.create(owner(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/revisor/audit-log-saved-views/" + saved.id()))
                .cacheControl(CacheControl.noStore()).body(saved);
    }

    @PutMapping(value = "/{viewId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AuditLogSavedViewResponse> update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID viewId,
            @Valid @RequestBody SaveAuditLogViewRequest request)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(savedViews.update(owner(jwt), viewId, request));
    }

    private static UUID owner(Jwt jwt)
    {
        return UUID.fromString(jwt.getSubject());
    }
}
