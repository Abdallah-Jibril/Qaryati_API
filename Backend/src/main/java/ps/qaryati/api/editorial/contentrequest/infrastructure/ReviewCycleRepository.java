package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.editorial.contentrequest.domain.ReviewCycle;

import java.util.UUID;

/** Persistence operations for review cycle records. */
public interface ReviewCycleRepository extends Repository<ReviewCycle, UUID>
{
    /**
     * Checks whether a review cycle record matches the given reviewer ID and status.
     *
     * @param reviewerId the assigned revisor ID
     * @param status the status used for validation or filtering
     * @return whether the stated condition holds
     */
    boolean existsByReviewerIdAndStatus(UUID reviewerId, String status);
}
