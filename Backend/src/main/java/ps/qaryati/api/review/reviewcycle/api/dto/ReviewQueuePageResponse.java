package ps.qaryati.api.review.reviewcycle.api.dto;

import java.util.List;

public record ReviewQueuePageResponse(
        List<ReviewQueueItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        ReviewQueueSort sort
) {}
