package ps.qaryati.api.reference.source.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;

import java.util.List;
import java.util.UUID;

/** Reads source records within the caller’s applicable scope. */
@Service
@Transactional(readOnly = true)
public class SourceQueryService
{
    private final SourceRepository sourceRepository;

    /**
     * Creates a source query service with its required collaborators or values.
     *
     * @param sourceRepository the source repository used by this component
     */
    public SourceQueryService(SourceRepository sourceRepository)
    {
        this.sourceRepository = sourceRepository;
    }

    /**
     * Returns the list sources for this source.
     *
     * @return the matching results in response order
     */
    public List<SourceSummaryResponse> listSources()
    {
        return sourceRepository
                .findAllByOrderByTitleAsc()
                .stream()
                .map(SourceMapper::toSummary)
                .toList();
    }

    /**
     * Returns the source for the source.
     *
     * @param sourceId the catalog source ID
     * @return the resulting source detail response
     */
    public SourceDetailResponse getSource(UUID sourceId)
    {
        return sourceRepository.findById(sourceId)
                .map(SourceMapper::toDetail)
                .orElseThrow(SourceNotFoundException::new);
    }
}
