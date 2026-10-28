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

@Getter
@Entity
@Table(name = "sources")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Source extends BaseEntity
{
    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 50)
    private SourceType sourceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "authority_type", nullable = false, length = 50)
    private AuthorityType authorityType;

    @Column(name = "url", length = 1000)
    private String url;

    @Column(name = "publication_year")
    private Integer publicationYear;

    public Source(
            String title,
            SourceType sourceType,
            AuthorityType authorityType,
            String url,
            Integer publicationYear)
    {
        this.title = requireText(title, "title", 300);
        this.sourceType = requireValue(sourceType, "sourceType");
        this.authorityType = requireValue(authorityType, "authorityType");
        this.url = normalizeOptionalText(url, 1000);
        this.publicationYear = publicationYear;
    }

    private static String requireText(String value, String fieldName, int maximumLength)
    {
        if (value == null || value.isBlank())
        {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength)
        {
            throw new IllegalArgumentException(
                    fieldName + " must not exceed " + maximumLength + " characters"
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

    private static String normalizeOptionalText(String value, int maximumLength)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength)
        {
            throw new IllegalArgumentException(
                    "value must not exceed " + maximumLength + " characters"
            );
        }

        return normalizedValue;
    }
}