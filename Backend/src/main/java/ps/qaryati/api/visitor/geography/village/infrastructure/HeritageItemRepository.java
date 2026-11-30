package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.HeritageItem;
import java.util.*;

/** Persistence operations for heritage item records. */
public interface HeritageItemRepository extends Repository<HeritageItem, UUID>
{
    /**
     * Finds a heritage item record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching heritage item if present
     */
    Optional<HeritageItem> findByIdAndVillageId(UUID id, UUID villageId);

    /**
     * Lists the heritage records recorded for a village in display order.
     *
     * @param villageId the village identifier
     * @return the matching records
     */
    List<HeritageItem> findAllByVillageIdOrderByArabicNameAscIdAsc(UUID villageId);
}
