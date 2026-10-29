package ps.qaryati.api.reference.source.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class SourceQueryService
{
    private final SourceRepository sourceRepository;

    public SourceQueryService(SourceRepository sourceRepository)
    {
        this.sourceRepository = sourceRepository;
    }

    public List<SourceSummaryResponse> listSources()
    {
        return sourceRepository
                .findAllByOrderByTitleAsc()
                .stream()
                .map(SourceMapper::toSummary)
                .toList();
    }

    public SourceDetailResponse getSource(UUID sourceId)
    {
        return sourceRepository.findById(sourceId)
                .map(SourceMapper::toDetail)
                .orElseThrow(SourceNotFoundException::new);
    }
}
