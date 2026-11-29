package ps.qaryati.api.revisor.reviewrequest.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueuePageResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewRequestDetailResponse;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewCycleQueryRepository;

import java.util.UUID;

/** Validates review ownership and the active cycle before returning an integrity-checked snapshot. */
@Service
@Transactional(readOnly = true)
public class ReviewCycleQueryService
{
    private final ReviewCycleQueryRepository repository;
    private final ReviewSnapshotService snapshots;

    /**
     * Creates a review cycle query service with its required collaborators or values.
     *
     * @param repository the review cycle query repository used by this component
     * @param snapshots the review snapshot service used by this component
     */
    public ReviewCycleQueryService(ReviewCycleQueryRepository repository, ReviewSnapshotService snapshots)
    {
        this.repository = repository;
        this.snapshots = snapshots;
    }

    /**
     * Reads a page of active reviews assigned to the specified revisor.
     *
     * @param reviewerId the assigned revisor ID
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @param sort the requested ordering
     * @return the resulting review queue page response
     */
    public ReviewQueuePageResponse queue(UUID reviewerId, int page, int size, ReviewQueueSort sort)
    {
        var result = repository.findAssignedQueue(reviewerId, page, size, sort);
        int pages = result.total() == 0 ? 0 : (int) ((result.total() + size - 1) / size);
        return new ReviewQueuePageResponse(result.content(), page, size, result.total(), pages, sort);
    }

    /**
     * Checks the current reviewer and review state and returns the verified snapshot.
     *
     * @param reviewerId the assigned revisor ID
     * @param requestId the content request ID
     * @return the resulting review request detail response
     */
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
