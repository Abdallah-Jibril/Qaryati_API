package ps.qaryati.api.editor.villagedraft.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.editor.villagedraft.domain.ReviewCycle;

import java.util.UUID;
import java.util.Optional;

/** Persistence operations for review cycle records. */
public interface ReviewCycleRepository extends Repository<ReviewCycle, UUID>
{
    Optional<ReviewCycle> findByRequestIdAndCycleNumber(UUID requestId, int cycleNumber);
    /**
     * Checks whether a review cycle record matches the given reviewer ID and status.
     *
     * @param reviewerId the assigned revisor ID
     * @param status the status used for validation or filtering
     * @return whether the stated condition holds
     */
    boolean existsByReviewerIdAndStatus(UUID reviewerId, String status);

    /**
     * Locks the numbered cycle so only one decision can be recorded.
     *
     * @param requestId the content request ID
     * @param cycleNumber the request's current cycle number
     * @return the locked cycle, if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ReviewCycle> findLockedByRequestIdAndCycleNumber(UUID requestId, int cycleNumber);
}
