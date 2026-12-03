package ps.qaryati.api.editor.resubmission.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.editor.resubmission.api.dto.ResubmitRequest;
import ps.qaryati.api.editor.villagedraft.application.VillageSubmissionService;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.node.ObjectNode;

import java.util.UUID;

import static ps.qaryati.api.editor.EditorIdentity.owner;

/** Resubmits a corrected, editor-owned rejection using the original request identity. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/editor/submissions", produces = MediaType.APPLICATION_JSON_VALUE)
public class EditorResubmissionController
{
    private final VillageSubmissionService submissions;
    private final ResubmissionHypermediaAssembler hypermedia;

    @PostMapping(value = "/{submissionId}/resubmit", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ObjectNode> resubmit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID submissionId, @Valid @RequestBody ResubmitRequest body,
            HttpServletRequest request)
    {
        var result = submissions.resubmit(owner(jwt), submissionId, body.expectedVersion(),
                body.revisorId(), CorrelationIdFilter.getCorrelationId(request));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(hypermedia.submitted(result));
    }
}
