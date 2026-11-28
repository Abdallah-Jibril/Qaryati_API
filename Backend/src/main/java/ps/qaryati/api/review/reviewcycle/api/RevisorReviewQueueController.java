package ps.qaryati.api.review.reviewcycle.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueuePageResponse;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueueSort;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewRequestDetailResponse;
import ps.qaryati.api.review.reviewcycle.application.ReviewCycleQueryService;

import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/v1/revisor/review-requests")
public class RevisorReviewQueueController
{
    private final ReviewCycleQueryService service;

    public RevisorReviewQueueController(ReviewCycleQueryService service) { this.service = service; }

    @GetMapping
    public ReviewQueuePageResponse queue(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "NEWEST") ReviewQueueSort sort)
    {
        return service.queue(UUID.fromString(jwt.getSubject()), page, size, sort);
    }

    @GetMapping("/{requestId}")
    public ReviewRequestDetailResponse detail(@AuthenticationPrincipal Jwt jwt,
                                               @PathVariable UUID requestId)
    {
        return service.detail(UUID.fromString(jwt.getSubject()), requestId);
    }
}
