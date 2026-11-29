package ps.qaryati.api.reference.source.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;

/** Defines how the application handles source. */
@Getter
@Entity
@Table(name = "sources")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Source extends BaseEntity
{
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private SourceType type;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "authority_type", nullable = false, length = 30)
    private AuthorityType authorityType;

    @Column(name = "author", length = 100)
    private String author;

    @Column(name = "publisher", length = 100)
    private String publisher;

    @Column(name = "publication_year")
    private Integer publicationYear;

    @Column(name = "url", length = 2048)
    private String url;

    @Column(name = "notes")
    private String notes;

    /**
     * Creates a source with its required collaborators or values.
     *
     * @param details the details supplied to this operation
     */
    public Source(SourceDetails details)
    {
        update(details);
    }

    /**
     * Updates the source record with the supplied values.
     *
     * @param details the details supplied to this operation
     */
    public void update(SourceDetails details)
    {
        java.util.Objects.requireNonNull(details, "details must not be null");
        SourceType validatedType = requireValue(details.type(), "type");
        String normalizedTitle = requireText(details.title(), "title", 100);
        AuthorityType validatedAuthorityType =
                requireValue(details.authorityType(), "authorityType");
        String normalizedAuthor = normalizeOptionalText(details.author(), "author", 100);
        String normalizedPublisher = normalizeOptionalText(
                details.publisher(),
                "publisher",
                100
        );
        Integer validatedPublicationYear = validatePublicationYear(details.publicationYear());
        String normalizedUrl = normalizeUrl(details.url());
        String normalizedNotes = normalizeOptionalText(details.notes());

        this.type = validatedType;
        this.title = normalizedTitle;
        this.authorityType = validatedAuthorityType;
        this.author = normalizedAuthor;
        this.publisher = normalizedPublisher;
        this.publicationYear = validatedPublicationYear;
        this.url = normalizedUrl;
        this.notes = normalizedNotes;
    }

    /**
     * Requires text before continuing the source operation.
     *
     * @param value the value to convert or validate
     * @param fieldName the field name supplied to this operation
     * @param maximumLength the maximum length supplied to this operation
     * @return the require text value
     */
    private static String requireText(
            String value,
            String fieldName,
            int maximumLength)
    {
        if (value == null || value.isBlank())
        {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength)
        {
            throw new IllegalArgumentException(
                    fieldName + " must not exceed "
                            + maximumLength + " characters"
            );
        }

        return normalizedValue;
    }

    /**
     * Requires value before continuing the source operation.
     *
     * @param <T> the value type used by this declaration
     * @param value the value to convert or validate
     * @param fieldName the field name supplied to this operation
     * @return the resulting t
     */
    private static <T> T requireValue(T value, String fieldName)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }

        return value;
    }

    /**
     * Normalizes optional text for the source operation.
     *
     * @param value the value to convert or validate
     * @param fieldName the field name supplied to this operation
     * @param maximumLength the maximum length supplied to this operation
     * @return the normalize optional text value
     */
    private static String normalizeOptionalText(
            String value,
            String fieldName,
            int maximumLength)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength)
        {
            throw new IllegalArgumentException(
                    fieldName + " must not exceed "
                            + maximumLength + " characters"
            );
        }

        return normalizedValue;
    }

    /**
     * Normalizes optional text for the source operation.
     *
     * @param value the value to convert or validate
     * @return the normalize optional text value
     */
    private static String normalizeOptionalText(String value)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }

        return value.trim();
    }

    /**
     * Checks publication year against the source rules.
     *
     * @param publicationYear the publication year supplied to this operation
     * @return the resulting integer
     */
    private static Integer validatePublicationYear(Integer publicationYear)
    {
        if (publicationYear != null
                && (publicationYear < 1000 || publicationYear > 2200))
        {
            throw new IllegalArgumentException(
                    "publicationYear must be between 1000 and 2200"
            );
        }

        return publicationYear;
    }

    /**
     * Normalizes URL for the source operation.
     *
     * @param url the URL supplied to this operation
     * @return the normalize URL value
     */
    private static String normalizeUrl(String url)
    {
        String normalizedUrl = normalizeOptionalText(url, "url", 2048);

        if (normalizedUrl == null)
        {
            return null;
        }

        try
        {
            new URI(normalizedUrl).toURL();
        }
        catch (URISyntaxException | MalformedURLException | IllegalArgumentException exception)
        {
            throw new IllegalArgumentException("url must be a valid URL", exception);
        }

        return normalizedUrl;
    }
}
