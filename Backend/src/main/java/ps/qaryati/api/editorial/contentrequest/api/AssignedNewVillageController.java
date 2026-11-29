package ps.qaryati.api.editorial.contentrequest.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.application.*;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.node.ObjectNode;

import java.util.UUID;

/** Private access to Admin-created NEW_VILLAGE assignments. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/editor/new-village-assignments", produces = MediaType.APPLICATION_JSON_VALUE)
public class AssignedNewVillageController
{
    private final AssignedNewVillageQueryService queries;
    private final VillageDraftService commands;
    private final VillageSubmissionService submissions;
    private final AssignedNewVillageHypermediaAssembler hypermedia;

    @GetMapping
    public ResponseEntity<ObjectNode> list(@AuthenticationPrincipal Jwt jwt,
                                                          @Valid @ModelAttribute VillageDraftSearchRequest search)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(hypermedia.page(queries.list(editor(jwt), search), search));
    }

    @GetMapping("/{requestId}")
    public ResponseEntity<ObjectNode> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(hypermedia.draft(queries.get(editor(jwt), requestId)));
    }

    @PatchMapping(value = "/{requestId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ObjectNode> save(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId,
            @Valid @RequestBody SaveVillageDraftRequest body, HttpServletRequest request)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(hypermedia.draft(
                commands.saveAssignedNewVillage(editor(jwt), requestId, body,
                        CorrelationIdFilter.getCorrelationId(request))));
    }

    @PostMapping(value = "/{requestId}/submit", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VillageSubmissionResponse> submit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID requestId, @Valid @RequestBody SubmitVillageDraftRequest body,
            HttpServletRequest request)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(submissions.submitAssignedNewVillage(
                editor(jwt), requestId, body.expectedVersion(), body.revisorId(),
                CorrelationIdFilter.getCorrelationId(request)));
    }

    private static UUID editor(Jwt jwt)
    {
        if (jwt == null || !"EDITOR".equals(jwt.getClaimAsString("role")))
            throw new DraftException(org.springframework.http.HttpStatus.FORBIDDEN,
                    "QRY-EDT-FORBIDDEN", "Editor access is required.");
        try {
            if (jwt.getSubject() == null) throw new IllegalArgumentException("Missing subject.");
            return UUID.fromString(jwt.getSubject());
        }
        catch (IllegalArgumentException _) {
            throw new DraftException(org.springframework.http.HttpStatus.UNAUTHORIZED,
                    "QRY-EDT-INVALID-IDENTITY", "Invalid authenticated identity.");
        }
    }
}
