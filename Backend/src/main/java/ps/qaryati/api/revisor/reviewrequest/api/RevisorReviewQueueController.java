package ps.qaryati.api.revisor.reviewrequest.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueuePageResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewRequestDetailResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ApproveReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewApprovalResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.RejectReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewRejectionResponse;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewApprovalService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewRejectionService;
import ps.qaryati.api.visitor.geography.village.api.VillageNavigation;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.Map;
import java.util.UUID;

/** Exposes assigned reviews, their verified snapshots, and revisor decisions. */
@Validated
@RestController
@RequestMapping("/api/v1/revisor/review-requests")
public class RevisorReviewQueueController
{
    public static final int MAX_PAGE = 10000;
    public static final String APPROVAL_SEGMENT = "approve";
    public static final String REJECTION_SEGMENT = "reject";
    private final ReviewCycleQueryService service;
    private final ReviewApprovalService approvals;
    private final ReviewRejectionService rejections;

    /**
     * Creates a revisor review queue controller with its required collaborators or values.
     *
     * @param service the review cycle query service used by this component
     * @param approvals the command service for approving a frozen review
     * @param rejections the command service for rejecting a frozen review
     */
    public RevisorReviewQueueController(ReviewCycleQueryService service, ReviewApprovalService approvals,
                                        ReviewRejectionService rejections)
    {
        this.service = service;
        this.approvals = approvals;
        this.rejections = rejections;
    }

    /**
     * Lists active reviews assigned to the authenticated revisor in the requested order.
     *
     * @param jwt the authenticated staff token
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @param sort the requested ordering
     * @return the resulting review queue page response
     */
    @GetMapping
    public ReviewQueuePageResponse queue(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) @Max(MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "NEWEST") ReviewQueueSort sort)
    {
        return service.queue(UUID.fromString(jwt.getSubject()), page, size, sort);
    }

    /**
     * Returns a verified snapshot for an active review assigned to the current revisor.
     *
     * @param jwt the authenticated staff token
     * @param requestId the content request ID
     * @return the resulting review request detail response
     */
    @GetMapping("/{requestId}")
    public ReviewRequestDetailResponse detail(@AuthenticationPrincipal Jwt jwt,
                                               @PathVariable UUID requestId)
    {
        return service.detail(UUID.fromString(jwt.getSubject()), requestId);
    }

    /**
     * Approves the exact snapshot seen by the assigned revisor and applies its catalog changes.
     *
     * @param jwt the authenticated revisor identity
     * @param requestId the content request ID
     * @param approval the cycle ID and optional decision comment
     * @param request the HTTP request carrying the correlation ID
     * @return the recorded approval and navigation links
     */
    @PutMapping(value = "/{requestId}/" + APPROVAL_SEGMENT, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReviewApprovalResponse> approve(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID requestId, @Valid @RequestBody ApproveReviewRequest approval,
            HttpServletRequest request)
    {
        var result = approvals.approve(UUID.fromString(jwt.getSubject()), requestId, approval,
                CorrelationIdFilter.getCorrelationId(request));
        var links = Map.of("queue", ApiNavigation.get(ApiNavigation.route(RevisorReviewQueueController.class)),
                "village", VillageNavigation.details(result.villageId()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ReviewApprovalResponse(requestId, result.cycleId(), result.villageId(), "APPROVED",
                        result.reviewerId(), result.decidedAt(), result.appliedChanges(), links));
    }

    /**
     * Rejects the reviewed cycle and returns its recorded explanation.
     *
     * @param jwt the authenticated revisor identity
     * @param requestId the content request ID
     * @param rejection the cycle ID and required comment
     * @param request the HTTP request carrying the correlation ID
     * @return the rejection and a link to the remaining reviews
     */
    @PatchMapping(value = "/{requestId}/" + REJECTION_SEGMENT, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ReviewRejectionResponse> reject(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID requestId, @Valid @RequestBody RejectReviewRequest rejection,
            HttpServletRequest request)
    {
        var result = rejections.reject(UUID.fromString(jwt.getSubject()), requestId, rejection,
                CorrelationIdFilter.getCorrelationId(request));
        var queue = ApiNavigation.get(ApiNavigation.route(RevisorReviewQueueController.class));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ReviewRejectionResponse(requestId, result.cycleId(), "REJECTED",
                        result.reviewerId(), result.decidedAt(), result.reviewComment(), Map.of("queue", queue)));
    }
}
