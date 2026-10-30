package ps.qaryati.api.reference.source.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.reference.source.api.dto.CreateSourceRequest;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.UpdateSourceRequest;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceDetails;
import ps.qaryati.api.reference.source.domain.SourcePolicy;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@Transactional
public class SourceCommandService
{
    private final SourceRepository sourceRepository;

    public SourceCommandService(SourceRepository sourceRepository)
    {
        this.sourceRepository = sourceRepository;
    }

    public SourceDetailResponse createSource(CreateSourceRequest request)
    {
        Objects.requireNonNull(request, "request must not be null");

        Source source = sourceFrom(request);
        rejectDuplicate(
                source,
                sourceRepository.findAllByType(source.getType())
        );

        return SourceMapper.toDetail(sourceRepository.saveAndFlush(source));
    }

    public SourceDetailResponse updateSource(
            UUID sourceId,
            UpdateSourceRequest request
    )
    {
        Objects.requireNonNull(sourceId, "sourceId must not be null");
        Objects.requireNonNull(request, "request must not be null");

        Source source = sourceRepository.findById(sourceId)
                .orElseThrow(SourceNotFoundException::new);
        Source proposedSource = sourceFrom(request);

        rejectDuplicate(
                proposedSource,
                sourceRepository.findAllByTypeAndIdNot(
                        proposedSource.getType(),
                        sourceId
                )
        );

        source.update(new SourceDetails(
                request.type(),
                request.title(),
                request.authorityType(),
                request.author(),
                request.publisher(),
                request.publicationYear(),
                request.url(),
                request.notes()
        ));

        return SourceMapper.toDetail(sourceRepository.saveAndFlush(source));
    }

    private static void rejectDuplicate(
            Source proposedSource,
            List<Source> candidates
    )
    {
        // Best-effort only: V1 has no unique constraint preventing concurrent duplicates.
        if (candidates.stream().anyMatch(
                candidate -> SourcePolicy.areDuplicates(candidate, proposedSource)
        ))
        {
            throw new DuplicateSourceException();
        }
    }

    private static Source sourceFrom(CreateSourceRequest request)
    {
        return new Source(new SourceDetails(
                request.type(),
                request.title(),
                request.authorityType(),
                request.author(),
                request.publisher(),
                request.publicationYear(),
                request.url(),
                request.notes()
        ));
    }

    private static Source sourceFrom(UpdateSourceRequest request)
    {
        return new Source(new SourceDetails(
                request.type(),
                request.title(),
                request.authorityType(),
                request.author(),
                request.publisher(),
                request.publicationYear(),
                request.url(),
                request.notes()
        ));
    }
}
