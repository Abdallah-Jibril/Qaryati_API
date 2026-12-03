package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.HistoricalEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Reads chronological historical events belonging to a village. */
public interface HistoricalEventRepository extends Repository<HistoricalEvent, UUID>
{
    /**
     * Finds a historical event record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching historical event if present
     */
    Optional<HistoricalEvent> findByIdAndVillageId(UUID id, UUID villageId);

    /**
     * Finds historical event records matching village ID.
     *
     * @param villageId the village ID
     * @return the matching results in response order
     */
    List<HistoricalEvent> findAllByVillageIdOrderByStartYearAscIdAsc(UUID villageId);
}
