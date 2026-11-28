package ps.qaryati.api.review.reviewcycle.api.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewQueueItemResponse(
        UUID requestId,
        UUID reviewCycleId,
        int cycleNumber,
        UUID villageId,
        String villageArabicName,
        String villageEnglishName,
        String requestType,
        String title,
        Instant submittedAt
) {}
