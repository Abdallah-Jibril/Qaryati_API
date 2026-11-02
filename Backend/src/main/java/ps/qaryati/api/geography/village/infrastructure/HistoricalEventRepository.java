package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.HistoricalEvent;
import java.util.*;

public interface HistoricalEventRepository extends Repository<HistoricalEvent, UUID>
{
    Optional<HistoricalEvent> findByIdAndVillageId(UUID id, UUID villageId);
}
