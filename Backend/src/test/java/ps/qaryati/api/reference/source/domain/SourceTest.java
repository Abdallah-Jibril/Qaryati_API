package ps.qaryati.api.reference.source.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SourceTest
{
    @Test
    void shouldNormalizeValidSourceValues()
    {
        Source source = createSource(
                " Source title ",
                " Author ",
                " Publisher ",
                2024,
                " https://example.com/source ",
                " Notes "
        );

        assertAll(
                () -> assertEquals(SourceType.BOOK, source.getType()),
                () -> assertEquals("Source title", source.getTitle()),
                () -> assertEquals(AuthorityType.OFFICIAL, source.getAuthorityType()),
                () -> assertEquals("Author", source.getAuthor()),
                () -> assertEquals("Publisher", source.getPublisher()),
                () -> assertEquals(2024, source.getPublicationYear()),
                () -> assertEquals("https://example.com/source", source.getUrl()),
                () -> assertEquals("Notes", source.getNotes())
        );
    }

    @Test
    void shouldNormalizeBlankOptionalTextToNull()
    {
        Source source = createSource("Title", " ", " ", null, " ", " ");

        assertAll(
                () -> assertNull(source.getAuthor()),
                () -> assertNull(source.getPublisher()),
                () -> assertNull(source.getPublicationYear()),
                () -> assertNull(source.getUrl()),
                () -> assertNull(source.getNotes())
        );
    }

    @Test
    void shouldRejectMissingRequiredValues()
    {
        SourceDetails missingType = new SourceDetails(
                null, "Title", AuthorityType.OFFICIAL, null, null, null, null, null
        );
        SourceDetails missingTitle = new SourceDetails(
                SourceType.BOOK, " ", AuthorityType.OFFICIAL, null, null, null, null, null
        );
        SourceDetails missingAuthority = new SourceDetails(
                SourceType.BOOK, "Title", null, null, null, null, null, null
        );

        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Source(missingType)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Source(missingTitle)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new Source(missingAuthority))
        );
    }

    @Test
    void shouldRejectTextLongerThanConfirmedMaximums()
    {
        String textLongerThan100Characters = "A".repeat(101);
        String urlLongerThan2048Characters =
                "https://example.com/" + "a".repeat(2029);

        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> createSource(textLongerThan100Characters, null, null,
                                null, null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> createSource("Title", textLongerThan100Characters, null,
                                null, null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> createSource("Title", null, textLongerThan100Characters,
                                null, null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> createSource("Title", null, null,
                                null, urlLongerThan2048Characters, null))
        );
    }

    @Test
    void shouldAcceptPublicationYearBoundaries()
    {
        assertAll(
                () -> assertEquals(1000,
                        createSource("Title", null, null, 1000, null, null)
                                .getPublicationYear()),
                () -> assertEquals(2200,
                        createSource("Title", null, null, 2200, null, null)
                                .getPublicationYear())
        );
    }

    @Test
    void shouldRejectPublicationYearOutsideConfirmedRange()
    {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> createSource("Title", null, null, 999, null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> createSource("Title", null, null, 2201, null, null))
        );
    }

    @Test
    void shouldRejectInvalidUrl()
    {
        assertThrows(
                IllegalArgumentException.class,
                () -> createSource("Title", null, null, null, "not a url", null)
        );
    }

    @Test
    void shouldUpdateUsingConstructorValidationAndNormalizationRules()
    {
        Source source = createSource(
                "Original title",
                null,
                null,
                null,
                null,
                null
        );

        source.update(new SourceDetails(
                SourceType.RESEARCH_PAPER,
                " Updated title ",
                AuthorityType.ACADEMIC,
                " Author ",
                " Publisher ",
                2025,
                " https://example.com/paper ",
                " Notes "
        ));

        assertAll(
                () -> assertEquals(SourceType.RESEARCH_PAPER, source.getType()),
                () -> assertEquals("Updated title", source.getTitle()),
                () -> assertEquals(AuthorityType.ACADEMIC, source.getAuthorityType()),
                () -> assertEquals("Author", source.getAuthor()),
                () -> assertEquals("Publisher", source.getPublisher()),
                () -> assertEquals(2025, source.getPublicationYear()),
                () -> assertEquals("https://example.com/paper", source.getUrl()),
                () -> assertEquals("Notes", source.getNotes())
        );
    }

    @Test
    void shouldNotPartiallyUpdateWhenAValueIsInvalid()
    {
        Source source = createSource(
                "Original title",
                "Original author",
                null,
                2024,
                null,
                null
        );

        SourceDetails invalidDetails = new SourceDetails(
                SourceType.BOOK,
                "Changed title",
                AuthorityType.OFFICIAL,
                "Changed author",
                null,
                999,
                null,
                null
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> source.update(invalidDetails)
        );

        assertAll(
                () -> assertEquals("Original title", source.getTitle()),
                () -> assertEquals("Original author", source.getAuthor()),
                () -> assertEquals(2024, source.getPublicationYear())
        );
    }

    @Test
    void shouldExposeOnlyConfirmedEnumValues()
    {
        assertAll(
                () -> assertArrayEquals(
                        new String[]{"BOOK", "OFFICIAL_REPORT", "RESEARCH_PAPER",
                                "ARCHIVE", "WEBSITE", "NEWS_ARTICLE", "ORAL_HISTORY", "OTHER"},
                        enumNames(SourceType.values())
                ),
                () -> assertArrayEquals(
                        new String[]{"OFFICIAL", "ACADEMIC", "LOCAL_INSTITUTION",
                                "NEWS", "COMMUNITY", "PERSONAL", "UNKNOWN"},
                        enumNames(AuthorityType.values())
                )
        );
    }

    private static Source createSource(
            String title,
            String author,
            String publisher,
            Integer publicationYear,
            String url,
            String notes)
    {
        return new Source(new SourceDetails(
                SourceType.BOOK,
                title,
                AuthorityType.OFFICIAL,
                author,
                publisher,
                publicationYear,
                url,
                notes
        ));
    }

    private static String[] enumNames(Enum<?>[] values)
    {
        return java.util.Arrays.stream(values)
                .map(Enum::name)
                .toArray(String[]::new);
    }
}
