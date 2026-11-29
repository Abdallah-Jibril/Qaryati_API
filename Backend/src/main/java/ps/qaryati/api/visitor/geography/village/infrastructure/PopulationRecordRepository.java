package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.PopulationRecord;
import java.util.*;

/** Persistence operations for population record records. */
public interface PopulationRecordRepository extends Repository<PopulationRecord, UUID>
{
    /**
     * Finds a population record record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching population record if present
     */
    Optional<PopulationRecord> findByIdAndVillageId(UUID id, UUID villageId);
}
