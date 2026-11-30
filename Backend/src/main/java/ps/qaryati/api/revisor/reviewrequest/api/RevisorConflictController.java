package ps.qaryati.api.revisor.reviewrequest.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ConflictResolutionResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ResolveConflictRequest;
import ps.qaryati.api.revisor.reviewrequest.application.ConflictResolutionService;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.Map;
import java.util.UUID;

/** Exposes conflict resolution for the revisor assigned to an active review cycle. */
@RestController
@RequestMapping("/api/v1/revisor/review-requests/{requestId}/conflicts")
@RequiredArgsConstructor
public class RevisorConflictController
{
    private final ConflictResolutionService resolutions;

    /**
     * Records the first final resolution of a conflict belonging to the exact active review snapshot.
     *
     * @param jwt the authenticated revisor identity
     * @param requestId the active review request ID
     * @param conflictId the conflict ID
     * @param command the cycle ID, selected resolution, and rationale
     * @param request the HTTP request carrying the correlation ID
     * @return the recorded resolution and navigation back to the review
     */
    @PutMapping(value = "/{conflictId}/resolution", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ConflictResolutionResponse> resolve(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID requestId,
            @PathVariable UUID conflictId,
            @Valid @RequestBody ResolveConflictRequest command,
            HttpServletRequest request)
    {
        var result = resolutions.resolve(UUID.fromString(jwt.getSubject()), requestId, conflictId, command,
                CorrelationIdFilter.getCorrelationId(request));
        var links = Map.of(
                "review", ApiNavigation.item(RevisorReviewQueueController.class, requestId),
                "queue", ApiNavigation.get(ApiNavigation.route(RevisorReviewQueueController.class)));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ConflictResolutionResponse(requestId, result.reviewCycleId(), result.conflictId(),
                        result.status(), result.resolutionType(), result.resolutionReason(), result.resolvedBy(),
                        result.resolvedAt(), links));
    }
}
