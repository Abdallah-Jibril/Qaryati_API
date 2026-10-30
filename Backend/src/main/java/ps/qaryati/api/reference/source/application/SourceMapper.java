package ps.qaryati.api.reference.source.application;

import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.domain.Source;

import java.util.Objects;

public final class SourceMapper
{
    private SourceMapper()
    {
    }

    public static SourceSummaryResponse toSummary(Source source)
    {
        Objects.requireNonNull(source, "source must not be null");

        return new SourceSummaryResponse(
                source.getId(),
                source.getType(),
                source.getTitle(),
                source.getAuthorityType(),
                source.getAuthor(),
                source.getPublisher(),
                source.getPublicationYear()
        );
    }

    public static SourceDetailResponse toDetail(Source source)
    {
        Objects.requireNonNull(source, "source must not be null");

        return new SourceDetailResponse(
                source.getId(),
                source.getType(),
                source.getTitle(),
                source.getAuthorityType(),
                source.getAuthor(),
                source.getPublisher(),
                source.getPublicationYear(),
                source.getUrl(),
                source.getNotes(),
                source.getCreatedAt(),
                source.getUpdatedAt()
        );
    }
}
