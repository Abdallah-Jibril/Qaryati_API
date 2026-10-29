package ps.qaryati.api.reference.source.api.dto;

import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;

import java.util.UUID;

public record SourceSummaryResponse(
        UUID id,
        SourceType type,
        String title,
        AuthorityType authorityType,
        String author,
        String publisher,
        Integer publicationYear
)
{
}
