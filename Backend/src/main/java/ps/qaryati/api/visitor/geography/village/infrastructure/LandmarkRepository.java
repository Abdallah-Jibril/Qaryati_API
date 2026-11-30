package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.Landmark;
import java.util.*;

/** Persistence operations for landmark records. */
public interface LandmarkRepository extends Repository<Landmark, UUID>
{
    /**
     * Finds a landmark record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching landmark if present
     */
    Optional<Landmark> findByIdAndVillageId(UUID id, UUID villageId);

    /**
     * Lists the landmarks recorded for a village in display order.
     *
     * @param villageId the village identifier
     * @return the matching records
     */
    List<Landmark> findAllByVillageIdOrderByArabicNameAscIdAsc(UUID villageId);
}
