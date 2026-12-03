package ps.qaryati.api.editor.villagedraft.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.application.*;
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

    /** Pages the signed-in editor's open assignments for new villages. */
    @GetMapping
    public ResponseEntity<ObjectNode> list(@AuthenticationPrincipal Jwt jwt,
                                                          @Valid @ModelAttribute VillageDraftSearchRequest search)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(hypermedia.page(editor(jwt), queries.list(editor(jwt), search), search));
    }

    /** Returns the specified assignment and its draft changes for the assigned editor. */
    @GetMapping("/{requestId}")
    public ResponseEntity<ObjectNode> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(hypermedia.draft(editor(jwt), queries.getWithEvidence(editor(jwt), requestId)));
    }

    /** Saves changes and citations on the assigned new-village draft. */
    @PatchMapping(value = "/{requestId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ObjectNode> save(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId,
            @Valid @RequestBody SaveVillageDraftRequest body, HttpServletRequest request)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(hypermedia.draft(editor(jwt),
                commands.saveAssignedNewVillage(editor(jwt), requestId, body,
                        CorrelationIdFilter.getCorrelationId(request))));
    }

    /** Submits the assigned draft and its supporting evidence to the selected revisor. */
    @PostMapping(value = "/{requestId}/submit", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VillageSubmissionResponse> submit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID requestId, @Valid @RequestBody SubmitVillageDraftRequest body,
            HttpServletRequest request)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(submissions.submitAssignedNewVillage(
                editor(jwt), requestId, body.expectedVersion(), body.revisorId(),
                CorrelationIdFilter.getCorrelationId(request)));
    }

    /** Checks the editor role and extracts a valid staff identifier from the token. */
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
