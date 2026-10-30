package ps.qaryati.api.reference.source.domain;

public record SourceDetails(
        SourceType type,
        String title,
        AuthorityType authorityType,
        String author,
        String publisher,
        Integer publicationYear,
        String url,
        String notes
)
{
}
