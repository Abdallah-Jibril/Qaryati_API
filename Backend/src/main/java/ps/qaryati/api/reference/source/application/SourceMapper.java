package ps.qaryati.api.reference.source.application;

import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.domain.Source;

import java.util.Objects;

/** Maps source records into the response model. */
public final class SourceMapper
{
    /** Initializes a source mapper. */
    private SourceMapper()
    {
    }

    /**
     * Maps the supplied source data to summary form.
     *
     * @param source the source supplied to this operation
     * @return the resulting source summary response
     */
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

    /**
     * Maps the supplied source data to detail form.
     *
     * @param source the source supplied to this operation
     * @return the resulting source detail response
     */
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
