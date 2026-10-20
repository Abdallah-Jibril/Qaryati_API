package ps.qaryati.api.geography.governorate.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.geography.governorate.infrastructure.GovernorateRepository;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class GovernorateQueryService
{
    private final GovernorateRepository governorateRepository;

    public GovernorateQueryService(GovernorateRepository governorateRepository)
    {
        this.governorateRepository = governorateRepository;
    }

    public List<GovernorateSummaryResponse> listGovernorates()
    {
        return governorateRepository
                .findAllByOrderByEnglishNameAsc()
                .stream()
                .map(GovernorateMapper::toSummary)
                .toList();
    }
}