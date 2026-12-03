package ps.qaryati.api.editor.villagedraft.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.application.*;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import java.net.URI;
import tools.jackson.databind.node.ObjectNode;
import java.util.UUID;

import static ps.qaryati.api.editor.EditorIdentity.owner;

/** Exposes drafts owned by the authenticated editor and checks the expected version on mutable operations. */
@RestController
@RequestMapping(value = "/api/v1/editor", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class EditorVillageDraftController
{
    private final VillageDraftService commands;
    private final VillageDraftQueryService queries;
    private final DraftHypermediaAssembler hypermedia;
    private final VillageSubmissionService submissions;

    /**
     * Freezes the editor's current draft and sends it to the selected revisor.
     *
     * @param jwt the authenticated editor token
     * @param draftId the draft to submit
     * @param body the expected draft version and selected revisor
     * @param request the HTTP request that supplies the correlation ID
     * @return the submission ID, status, version, and timestamp
     */
    @PostMapping("/drafts/{draftId}/submit")
    public VillageSubmissionResponse submit(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID draftId,
            @Valid @RequestBody SubmitVillageDraftRequest body, HttpServletRequest request)
    {
        return submissions.submit(owner(jwt), draftId, body.expectedVersion(), body.revisorId(),
                CorrelationIdFilter.getCorrelationId(request));
    }

    /**
     * Creates or updates an editor draft after validating the proposed changes, sources, and expected version.
     *
     * @param jwt the authenticated staff token
     * @param villageId the village ID
     * @param body the submitted request body
     * @param request the request values validated before applying the operation
     * @return the HTTP response with its status, headers, and response body
     */
    @PatchMapping("/villages/{villageId}")
    public ResponseEntity<ObjectNode> save(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID villageId, @Valid @RequestBody SaveVillageDraftRequest body,
            HttpServletRequest request)
    {
        var saved = commands.save(owner(jwt), villageId, body, CorrelationIdFilter.getCorrelationId(request));
        var response = hypermedia.draft(owner(jwt), saved.draft());
        return saved.created()
                ? ResponseEntity.created(URI.create("/api/v1/editor/drafts/" + saved.draft().requestId())).body(response)
                : ResponseEntity.ok(response);

    }

    /**
     * Lists drafts owned by the authenticated editor with pagination and available links.
     *
     * @param jwt the authenticated staff token
     * @param search the filters and pagination selected by the caller
     * @return the resulting object node
     */
    @GetMapping("/drafts")
    public ObjectNode list(@AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute VillageDraftSearchRequest search)
    {
        return hypermedia.page(owner(jwt), queries.list(owner(jwt), search), search);

    }

    /**
     * Returns the requested draft only when it belongs to the authenticated editor.
     *
     * @param jwt the authenticated staff token
     * @param requestId the content request ID
     * @return the resulting object node
     */
    @GetMapping("/drafts/{requestId}")
    public ObjectNode get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId)
    {
        return hypermedia.draft(owner(jwt), queries.get(owner(jwt), requestId));

    }

    /**
     * Removes one proposal from the editor’s draft using the expected version.
     *
     * @param jwt the authenticated staff token
     * @param requestId the content request ID
     * @param changeId the proposed change ID
     * @param expectedVersion the version returned by the most recent draft read
     * @param request the request values validated before applying the operation
     * @return the resulting object node
     */
    @DeleteMapping("/drafts/{requestId}/changes/{changeId}")
    public ObjectNode remove(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId,
            @PathVariable UUID changeId, @RequestParam long expectedVersion, HttpServletRequest request)
    {
        return hypermedia.draft(owner(jwt), commands.remove(owner(jwt), requestId, changeId, expectedVersion,
                CorrelationIdFilter.getCorrelationId(request)));

    }

}
