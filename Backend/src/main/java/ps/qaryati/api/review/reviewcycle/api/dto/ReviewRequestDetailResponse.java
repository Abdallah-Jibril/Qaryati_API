package ps.qaryati.api.review.reviewcycle.api.dto;

import ps.qaryati.api.review.reviewcycle.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.SourceSnapshot;

import java.time.Instant;
import java.util.UUID;

public record ReviewRequestDetailResponse(
        UUID requestId,
        UUID reviewCycleId,
        int cycleNumber,
        String requestStatus,
        String reviewCycleStatus,
        String requestType,
        String title,
        VillageSummary village,
        Instant submittedAt,
        String snapshotHash,
        ContentSnapshot contentSnapshot,
        SourceSnapshot sourceSnapshot
)
{
    public record VillageSummary(UUID id, String arabicName, String englishName) {}
}
