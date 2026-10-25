package ps.qaryati.api.geography.village.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class VillageQueryService
{
    private static final String PUBLISHED_STATUS = "PUBLISHED";

    private final VillageRepository villageRepository;

    public VillageQueryService(VillageRepository villageRepository)
    {
        this.villageRepository = villageRepository;
    }

    public List<VillageSummaryResponse> listPublishedVillages()
    {
        return villageRepository
                .findAllByStatusOrderByEnglishNameAsc(PUBLISHED_STATUS)
                .stream()
                .map(VillageMapper::toSummary)
                .toList();
    }
}