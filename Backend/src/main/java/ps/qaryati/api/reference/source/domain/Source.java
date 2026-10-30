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

    public Source(
            SourceType type,
            String title,
            AuthorityType authorityType,
            String author,
            String publisher,
            Integer publicationYear,
            String url,
            String notes)
    {
        update(
                type,
                title,
                authorityType,
                author,
                publisher,
                publicationYear,
                url,
                notes
        );
    }

    public void update(
            SourceType type,
            String title,
            AuthorityType authorityType,
            String author,
            String publisher,
            Integer publicationYear,
            String url,
            String notes)
    {
        SourceType validatedType = requireValue(type, "type");
        String normalizedTitle = requireText(title, "title", 100);
        AuthorityType validatedAuthorityType =
                requireValue(authorityType, "authorityType");
        String normalizedAuthor = normalizeOptionalText(author, "author", 100);
        String normalizedPublisher = normalizeOptionalText(
                publisher,
                "publisher",
                100
        );
        Integer validatedPublicationYear = validatePublicationYear(publicationYear);
        String normalizedUrl = normalizeUrl(url);
        String normalizedNotes = normalizeOptionalText(notes);

        this.type = validatedType;
        this.title = normalizedTitle;
        this.authorityType = validatedAuthorityType;
        this.author = normalizedAuthor;
        this.publisher = normalizedPublisher;
        this.publicationYear = validatedPublicationYear;
        this.url = normalizedUrl;
        this.notes = normalizedNotes;
    }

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

    private static <T> T requireValue(T value, String fieldName)
    {
        if (value == null)
        {
            throw new IllegalArgumentException(fieldName + " must not be null");
        }

        return value;
    }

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

    private static String normalizeOptionalText(String value)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }

        return value.trim();
    }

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
