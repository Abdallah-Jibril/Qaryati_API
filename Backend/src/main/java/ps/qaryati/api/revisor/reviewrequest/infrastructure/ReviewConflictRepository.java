package ps.qaryati.api.revisor.reviewrequest.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.revisor.reviewrequest.domain.ReviewConflict;

import java.util.Optional;
import java.util.UUID;

/** Persistence operations for resolving a recorded review conflict exactly once. */
public interface ReviewConflictRepository extends Repository<ReviewConflict, UUID>
{
    /**
     * Loads and locks the conflict so concurrent resolution attempts are serialized.
     *
     * @param id the conflict ID
     * @return the locked conflict, if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<ReviewConflict> findLockedById(UUID id);
}
