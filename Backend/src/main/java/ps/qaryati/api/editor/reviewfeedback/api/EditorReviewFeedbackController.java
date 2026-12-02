package ps.qaryati.api.editor.reviewfeedback.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.editor.reviewfeedback.api.dto.ReviewFeedbackResponse;
import ps.qaryati.api.editor.reviewfeedback.application.EditorReviewFeedbackService;

import java.util.UUID;

import static ps.qaryati.api.editor.EditorIdentity.owner;

/** Exposes an editor's review feedback and preserved history. */
@RestController
@RequestMapping(value = "/api/v1/editor/submissions", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class EditorReviewFeedbackController
{
    private final EditorReviewFeedbackService feedback;

    @GetMapping("/{submissionId}/review")
    public ResponseEntity<ReviewFeedbackResponse> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID submissionId)
    {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(feedback.get(owner(jwt), submissionId));
    }
}
