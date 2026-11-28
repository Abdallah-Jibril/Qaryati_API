package ps.qaryati.api.review.reviewcycle.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueuePageResponse;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewQueueSort;
import ps.qaryati.api.review.reviewcycle.api.dto.ReviewRequestDetailResponse;
import ps.qaryati.api.review.reviewcycle.infrastructure.ReviewCycleQueryRepository;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ReviewCycleQueryService
{
    private final ReviewCycleQueryRepository repository;
    private final ReviewSnapshotService snapshots;

    public ReviewCycleQueryService(ReviewCycleQueryRepository repository, ReviewSnapshotService snapshots)
    {
        this.repository = repository;
        this.snapshots = snapshots;
    }

    public ReviewQueuePageResponse queue(UUID reviewerId, int page, int size, ReviewQueueSort sort)
    {
        var result = repository.findAssignedQueue(reviewerId, page, size, sort);
        int pages = result.total() == 0 ? 0 : (int) ((result.total() + size - 1) / size);
        return new ReviewQueuePageResponse(result.content(), page, size, result.total(), pages, sort);
    }

    public ReviewRequestDetailResponse detail(UUID reviewerId, UUID requestId)
    {
        var row = repository.findCurrent(requestId).orElseThrow(() ->
                repository.requestExists(requestId) ? ReviewCycleException.inactive() : ReviewCycleException.notFound());
        if (!row.reviewerId().equals(reviewerId)) throw ReviewCycleException.forbidden();
        if (!"PENDING_REVIEW".equals(row.requestStatus()) || !"IN_REVIEW".equals(row.cycleStatus()))
            throw ReviewCycleException.inactive();
        var verified = snapshots.verify(row.contentJson(), row.sourceJson(), row.snapshotHash());
        return new ReviewRequestDetailResponse(row.requestId(), row.cycleId(), row.cycleNumber(),
                row.requestStatus(), row.cycleStatus(), row.requestType(), row.title(),
                new ReviewRequestDetailResponse.VillageSummary(row.villageId(), row.villageArabicName(),
                        row.villageEnglishName()), row.submittedAt(), row.snapshotHash(),
                verified.content(), verified.sources());
    }
}
