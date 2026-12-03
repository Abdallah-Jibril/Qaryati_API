package ps.qaryati.api.visitor.geography.governorate.application;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.infrastructure.GovernorateRepository;
import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository;

import java.time.Duration;
import java.util.List;

/** Reads governorate records within the caller’s applicable scope. */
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

    /**
     * Returns the list governorates for this governorate.
     *
     * @return the matching results in response order
     */
    public List<GovernorateSummaryResponse> listGovernorates()
    {
        return governoratesCache.get(revisions.governoratesRevision(), key -> governorateRepository
                .findAllByOrderByEnglishNameAsc()
                .stream()
                .map(GovernorateMapper::toSummary)
                .toList());
    }
}
