package ps.qaryati.api.editor.deletedraft.api;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.editor.EditorIdentity;
import ps.qaryati.api.editor.villagedraft.api.DraftHypermediaAssembler;
import ps.qaryati.api.editor.villagedraft.application.VillageDraftService;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

/** Exposes deletion of an editor's eligible never-submitted draft. */
@RestController
@RequestMapping(value = "/api/v1/editor", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class EditorDraftDeletionController
{
    private final VillageDraftService drafts;

    /**
     * Deletes the authenticated editor's draft at the expected version and links to their draft list.
     *
     * @param jwt the authenticated editor token
     * @param requestId the draft identifier
     * @param expectedVersion the version returned by the most recent draft read
     * @param request the HTTP request carrying the correlation ID
     * @return HTTP 204 with the drafts navigation header
     */
    @DeleteMapping("/drafts/{requestId}")
    public ResponseEntity<Void> deleteDraft(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID requestId,
            @RequestParam long expectedVersion, HttpServletRequest request)
    {
        drafts.deleteDraft(EditorIdentity.owner(jwt), requestId, expectedVersion,
                CorrelationIdFilter.getCorrelationId(request));
        return ResponseEntity.noContent()
                .header(HttpHeaders.LINK, ApiNavigation.header(DraftHypermediaAssembler.draftsLink(), "drafts"))
                .build();
    }
}
