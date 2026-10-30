package ps.qaryati.api.reference.source.api.dto;

import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;

import java.time.Instant;
import java.util.UUID;

public record SourceDetailResponse(
        UUID id,
        SourceType type,
        String title,
        AuthorityType authorityType,
        String author,
        String publisher,
        Integer publicationYear,
        String url,
        String notes,
        Instant createdAt,
        Instant updatedAt
)
{
}
