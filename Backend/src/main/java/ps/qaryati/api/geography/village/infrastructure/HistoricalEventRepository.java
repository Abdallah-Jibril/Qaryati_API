package ps.qaryati.api.geography.village.infrastructure;

import org.springframework.data.repository.Repository;
import ps.qaryati.api.geography.village.domain.HistoricalEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HistoricalEventRepository extends Repository<HistoricalEvent, UUID>
{
    Optional<HistoricalEvent> findByIdAndVillageId(UUID id, UUID villageId);

    List<HistoricalEvent> findAllByVillageIdOrderByStartYearAscIdAsc(UUID villageId);
}
