package ps.qaryati.api.reference.source.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourcePolicyTest
{
    @Test
    void shouldRequireSameSourceType()
    {
        Source book = source(SourceType.BOOK, "Title", "Author", null, 2024, null);
        Source report = source(
                SourceType.OFFICIAL_REPORT,
                "Title",
                "Author",
                null,
                2024,
                null
        );

        assertFalse(SourcePolicy.areDuplicates(book, report));
    }

    @Test
    void shouldCompareUrlsByLowercasedSchemeAndHostAndIgnoreFragment()
    {
        Source first = source(
                SourceType.WEBSITE,
                "First title",
                null,
                null,
                null,
                " HTTPS://Example.COM/Path?ref=One#section-a "
        );
        Source second = source(
                SourceType.WEBSITE,
                "Second title",
                null,
                null,
                null,
                "https://example.com/Path?ref=One#section-b"
        );

        assertTrue(SourcePolicy.areDuplicates(first, second));
    }

    @Test
    void shouldPreserveUrlPathCaseQueryTrailingSlashAndPort()
    {
        Source base = source(
                SourceType.WEBSITE,
                "Title",
                "Author",
                null,
                2024,
                "https://example.com/Path?ref=One"
        );

        assertFalse(SourcePolicy.areDuplicates(base, source(
                SourceType.WEBSITE, "Title", "Author", null, 2024,
                "https://example.com/path?ref=One"
        )));
        assertFalse(SourcePolicy.areDuplicates(base, source(
                SourceType.WEBSITE, "Title", "Author", null, 2024,
                "https://example.com/Path?ref=Two"
        )));
        assertFalse(SourcePolicy.areDuplicates(base, source(
                SourceType.WEBSITE, "Title", "Author", null, 2024,
                "https://example.com/Path/?ref=One"
        )));
        assertFalse(SourcePolicy.areDuplicates(base, source(
                SourceType.WEBSITE, "Title", "Author", null, 2024,
                "https://example.com:8443/Path?ref=One"
        )));
    }

    @Test
    void shouldNotFallBackToBibliographicIdentityWhenBothUrlsExist()
    {
        Source first = source(
                SourceType.BOOK,
                "Same title",
                "Same author",
                "Same publisher",
                2024,
                "https://example.com/first"
        );
        Source second = source(
                SourceType.BOOK,
                "Same title",
                "Same author",
                "Same publisher",
                2024,
                "https://example.com/second"
        );

        assertFalse(SourcePolicy.areDuplicates(first, second));
    }

    @Test
    void shouldMatchNormalizedBibliographicIdentityWhenOneUrlIsMissing()
    {
        Source first = source(
                SourceType.BOOK,
                "  Village   History ",
                " LOCAL   HISTORIAN ",
                " Village Archive ",
                2024,
                null
        );
        Source second = source(
                SourceType.BOOK,
                "village history",
                "local historian",
                "village archive",
                2024,
                "https://example.com/book"
        );

        assertTrue(SourcePolicy.areDuplicates(first, second));
    }

    @Test
    void shouldNotMatchTitleOnlyBibliographicRecords()
    {
        Source first = source(SourceType.OTHER, "Generic title", null, null, null, null);
        Source second = source(SourceType.OTHER, " generic   title ", null, null, null, null);

        assertFalse(SourcePolicy.areDuplicates(first, second));
    }

    @Test
    void shouldIgnoreAuthorityTypeAndNotes()
    {
        Source first = new Source(new SourceDetails(
                SourceType.BOOK,
                "Title",
                AuthorityType.OFFICIAL,
                "Author",
                null,
                2024,
                null,
                "First notes"
        ));
        Source second = new Source(new SourceDetails(
                SourceType.BOOK,
                "Title",
                AuthorityType.PERSONAL,
                "Author",
                null,
                2024,
                null,
                "Second notes"
        ));

        assertTrue(SourcePolicy.areDuplicates(first, second));
    }

    private static Source source(
            SourceType type,
            String title,
            String author,
            String publisher,
            Integer publicationYear,
            String url)
    {
        return new Source(new SourceDetails(
                type,
                title,
                AuthorityType.UNKNOWN,
                author,
                publisher,
                publicationYear,
                url,
                null
        ));
    }
}
