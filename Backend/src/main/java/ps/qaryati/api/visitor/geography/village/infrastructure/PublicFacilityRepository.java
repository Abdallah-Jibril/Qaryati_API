package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.PublicFacility;
import java.util.*;

/** Persistence operations for public facility records. */
public interface PublicFacilityRepository extends Repository<PublicFacility, UUID>
{
    /**
     * Finds a public facility record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching public facility if present
     */
    Optional<PublicFacility> findByIdAndVillageId(UUID id, UUID villageId);

    /**
     * Lists the public facilities recorded for a village in display order.
     *
     * @param villageId the village identifier
     * @return the matching records
     */
    List<PublicFacility> findAllByVillageIdOrderByArabicNameAscIdAsc(UUID villageId);
}
