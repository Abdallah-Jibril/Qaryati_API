package ps.qaryati.api.editorial.contentrequest.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.application.*;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping(value = "/api/v1/editor", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class EditorVillageDraftController
{
    private final VillageDraftService commands;
    private final VillageDraftQueryService queries;

    @PatchMapping("/villages/{villageId}")
    public ResponseEntity<VillageDraftResponse> save(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID villageId, @Valid @RequestBody SaveVillageDraftRequest body,
            HttpServletRequest request)
    {
        var saved = commands.save(owner(jwt), villageId, body, CorrelationIdFilter.getCorrelationId(request));
        return saved.created()
                ? ResponseEntity.created(URI.create("/api/v1/editor/drafts/" + saved.draft().requestId())).body(saved.draft())
                : ResponseEntity.ok(saved.draft());
    }

    @GetMapping("/drafts")
    public VillageDraftPageResponse list(@AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute VillageDraftSearchRequest search)
    {
        return queries.list(owner(jwt), search);
    }

    @GetMapping("/drafts/{requestId}")
    public VillageDraftResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId)
    {
        return queries.get(owner(jwt), requestId);
    }

    @DeleteMapping("/drafts/{requestId}/changes/{changeId}")
    public VillageDraftResponse remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId,
            @PathVariable UUID changeId, @RequestParam long expectedVersion, HttpServletRequest request)
    {
        return commands.remove(owner(jwt), requestId, changeId, expectedVersion,
                CorrelationIdFilter.getCorrelationId(request));
    }

    private static UUID owner(Jwt jwt)
    {
        if (jwt == null || !"EDITOR".equals(jwt.getClaimAsString("role")))
            throw new DraftException(HttpStatus.FORBIDDEN, "QRY-EDT-FORBIDDEN", "Editor access is required.");
        try
        {
            String subject = jwt.getSubject();
            if (subject == null) throw new IllegalArgumentException("Missing subject.");
            return UUID.fromString(subject);
        }
        catch (IllegalArgumentException ex)
        {
            throw new DraftException(HttpStatus.UNAUTHORIZED, "QRY-EDT-INVALID-IDENTITY", "Invalid authenticated identity.");
        }
    }
}
