package ps.qaryati.api.geography.village.application;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ps.qaryati.api.geography.village.api.dto.VillageTimelineResponse.Event;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;
import ps.qaryati.api.geography.village.infrastructure.HistoricalEventRepository;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VillageTimelineService
{
    private final VillageRepository villages;
    private final HistoricalEventRepository events;

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Event> timeline(UUID villageId)
    {
        if (!villages.existsByIdAndStatus(villageId, AdministrativeStatus.PUBLISHED.name()))
        {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return events.findAllByVillageIdOrderByStartYearAscIdAsc(villageId)
                .stream()
                .map(event -> new Event(event.getId(), event.getTitle(), event.getDescription(),
                        event.getStartYear(), event.getEndYear(), event.getDatePrecision()))
                .toList();
    }
}
