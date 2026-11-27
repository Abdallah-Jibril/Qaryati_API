package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.editorial.contentrequest.domain.ReviewCycle;

import java.util.UUID;

public interface ReviewCycleRepository extends Repository<ReviewCycle, UUID>
{
    boolean existsByReviewerIdAndStatus(UUID reviewerId, String status);
}
