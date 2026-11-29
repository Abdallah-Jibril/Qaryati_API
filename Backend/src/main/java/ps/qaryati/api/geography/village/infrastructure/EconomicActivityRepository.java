package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.EconomicActivity;
import java.util.*;

/** Persistence operations for economic activity records. */
public interface EconomicActivityRepository extends Repository<EconomicActivity, UUID>
{
    /**
     * Finds a economic activity record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching economic activity if present
     */
    Optional<EconomicActivity> findByIdAndVillageId(UUID id, UUID villageId);
}
