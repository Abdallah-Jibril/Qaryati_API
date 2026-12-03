package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.EconomicActivity;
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

    /**
     * Lists the economic activities recorded for a village in display order.
     *
     * @param villageId the village identifier
     * @return the matching records
     */
    List<EconomicActivity> findAllByVillageIdOrderByArabicNameAscIdAsc(UUID villageId);
}
