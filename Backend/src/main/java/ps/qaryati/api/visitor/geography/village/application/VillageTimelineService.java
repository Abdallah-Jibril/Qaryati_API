package ps.qaryati.api.visitor.geography.village.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository;
import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository.PublishedVillageRevision;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageTimelineResponse.Event;
import ps.qaryati.api.visitor.geography.village.infrastructure.HistoricalEventRepository;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** Applies the workflow rules for village timeline. */
@Service
@RequiredArgsConstructor
public class VillageTimelineService
{
    private final PublicGeographyRevisionRepository revisions;
    private final HistoricalEventRepository events;
    private final Cache<PublishedVillageRevision, List<Event>> timelineCache = Caffeine.newBuilder()
            .maximumSize(512)
            .expireAfterWrite(Duration.ofMinutes(5))
            .build();

    /**
     * Reads the event list for a published village and reuses the cached list while its revision matches.
     *
     * @param villageId the village ID
     * @return the matching results in response order
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Event> timeline(UUID villageId)
    {
        PublishedVillageRevision revision = revisions.findPublishedTimelineRevision(villageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return timelineCache.get(revision, version -> loadEvents(version.villageId()));
    }

    /**
     * Loads and maps historical events in stable chronological order.
     *
     * @param villageId the village ID
     * @return the matching results in response order
     */
    private List<Event> loadEvents(UUID villageId)
    {
        return events.findAllByVillageIdOrderByStartYearAscIdAsc(villageId)
                .stream()
                .map(event -> new Event(event.getId(), event.getTitle(), event.getDescription(),
                        event.getStartYear(), event.getEndYear(), event.getDatePrecision()))
                .toList();
    }
}
