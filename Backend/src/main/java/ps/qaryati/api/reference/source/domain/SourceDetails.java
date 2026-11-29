package ps.qaryati.api.reference.source.domain;

/**
 * Values for source details.
 *
 * @param type the type supplied to this operation
 * @param title the title supplied to this operation
 * @param authorityType the authority type supplied to this operation
 * @param author the author supplied to this operation
 * @param publisher the publisher supplied to this operation
 * @param publicationYear the publication year supplied to this operation
 * @param url the URL supplied to this operation
 * @param notes the notes supplied to this operation
 */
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
