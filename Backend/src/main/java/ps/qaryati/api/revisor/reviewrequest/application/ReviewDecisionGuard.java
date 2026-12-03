package ps.qaryati.api.revisor.reviewrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.villagedraft.domain.ReviewCycle;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import ps.qaryati.api.editor.villagedraft.infrastructure.ReviewCycleRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewCycleQueryRepository;

import java.util.UUID;

/** Serializes decisions and checks that they apply to the assigned, verified snapshot. */
@Component
@RequiredArgsConstructor
class ReviewDecisionGuard
{
    static final String PENDING = "PENDING_REVIEW";

    private final VillageContentRequestRepository requests;
    private final ReviewCycleRepository cycles;
    private final ReviewCycleQueryRepository queries;
    private final ReviewSnapshotService snapshots;

    /**
     * Loads and locks the request and cycle in a decision transaction.
     *
     * @param revisorId the authenticated revisor
     * @param requestId the content request being decided
     * @param cycleId the exact cycle shown to the revisor
     * @return the locked records and their verified content snapshot
     */
    ActiveReview lockAndVerify(UUID revisorId, UUID requestId, UUID cycleId)
    {
        var request = requests.findLockedById(requestId).orElseThrow(ReviewCycleException::notFound);
        var cycle = cycles.findLockedByRequestIdAndCycleNumber(requestId, request.getCurrentReviewCycle())
                .orElseThrow(ReviewCycleException::inactive);
        if (!revisorId.equals(cycle.getReviewerId())) throw ReviewCycleException.forbidden();
        if (!cycle.getId().equals(cycleId) || !PENDING.equals(request.getStatus())
                || !"IN_REVIEW".equals(cycle.getStatus()))
            throw ReviewCycleException.inactive();

        var row = queries.findCurrent(requestId).orElseThrow(ReviewCycleException::inactive);
        var verified = snapshots.verify(row.contentJson(), row.sourceJson(), row.snapshotHash());
        return new ActiveReview(request, cycle, verified.content());
    }

    /**
     * The records available to the decision transaction after authorization and verification.
     *
     * @param request the locked content request
     * @param cycle the locked review cycle
     * @param content the verified snapshot of proposed changes
     */
    record ActiveReview(VillageContentRequest request, ReviewCycle cycle, ContentSnapshot content) {}
}
