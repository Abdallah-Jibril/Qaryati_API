package ps.qaryati.api.visitor.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.visitor.geography.village.domain.PopulationRecord;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for village population records. */
public interface PopulationRecordRepository extends Repository<PopulationRecord, UUID>
{
    /**
     * Finds a population record that belongs to the specified village.
     *
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the matching population record if present
     */
    Optional<PopulationRecord> findByIdAndVillageId(UUID id, UUID villageId);

    /**
     * Lists the village's population figures from newest to oldest.
     *
     * @param villageId the village ID
     * @return population records in stable display order
     */
    List<PopulationRecord> findAllByVillageIdOrderByReferenceYearDescRecordTypeAscIdAsc(UUID villageId);
}
