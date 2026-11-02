package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.PopulationRecord;
import java.util.*;

public interface PopulationRecordRepository extends Repository<PopulationRecord, UUID>
{
    Optional<PopulationRecord> findByIdAndVillageId(UUID id, UUID villageId);
}
