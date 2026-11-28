package ps.qaryati.api.geography.governorate.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.geography.governorate.infrastructure.GovernorateRepository;
import ps.qaryati.api.geography.infrastructure.PublicGeographyRevisionRepository;

import java.time.Duration;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class GovernorateQueryService
{
    private final GovernorateRepository governorateRepository;
    private final PublicGeographyRevisionRepository revisions;
    private final Cache<String, List<GovernorateSummaryResponse>> governoratesCache = Caffeine.newBuilder()
            .maximumSize(1)
            .expireAfterWrite(Duration.ofMinutes(15))
            .build();

    public List<GovernorateSummaryResponse> listGovernorates()
    {
        return governoratesCache.get(revisions.governoratesRevision(), key -> governorateRepository
                .findAllByOrderByEnglishNameAsc()
                .stream()
                .map(GovernorateMapper::toSummary)
                .toList());
    }
}
