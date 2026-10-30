package ps.qaryati.api.reference.source.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;

public final class SourcePolicy
{
    private SourcePolicy()
    {
    }

    /**
     * Provides best-effort duplicate detection. The V1 schema has no database
     * uniqueness constraint, so concurrent transactions can still insert duplicates.
     */
    public static boolean areDuplicates(Source first, Source second)
    {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");

        if (first.getType() != second.getType())
        {
            return false;
        }

        if (first.getUrl() != null && second.getUrl() != null)
        {
            return urlIdentity(first.getUrl()).equals(urlIdentity(second.getUrl()));
        }

        String firstAuthor = normalizeOptionalText(first.getAuthor());
        String secondAuthor = normalizeOptionalText(second.getAuthor());
        String firstPublisher = normalizeOptionalText(first.getPublisher());
        String secondPublisher = normalizeOptionalText(second.getPublisher());

        boolean hasMeaningfulBibliographicField = firstAuthor != null
                || secondAuthor != null
                || firstPublisher != null
                || secondPublisher != null
                || first.getPublicationYear() != null
                || second.getPublicationYear() != null;

        return hasMeaningfulBibliographicField
                && normalizeText(first.getTitle()).equals(normalizeText(second.getTitle()))
                && Objects.equals(firstAuthor, secondAuthor)
                && Objects.equals(firstPublisher, secondPublisher)
                && Objects.equals(
                        first.getPublicationYear(),
                        second.getPublicationYear()
                );
    }

    private static String normalizeOptionalText(String value)
    {
        if (value == null || value.isBlank())
        {
            return null;
        }

        return normalizeText(value);
    }

    private static String normalizeText(String value)
    {
        return value.trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private static UrlIdentity urlIdentity(String url)
    {
        try
        {
            URI uri = new URI(url.trim());
            String scheme = uri.getScheme() == null
                    ? null
                    : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost() == null
                    ? null
                    : uri.getHost().toLowerCase(Locale.ROOT);

            return new UrlIdentity(
                    scheme,
                    uri.getRawUserInfo(),
                    host,
                    host == null ? uri.getRawAuthority() : null,
                    uri.getPort(),
                    uri.getRawPath(),
                    uri.getRawQuery(),
                    uri.isOpaque() ? uri.getRawSchemeSpecificPart() : null
            );
        }
        catch (URISyntaxException exception)
        {
            throw new IllegalArgumentException("url must be a valid URL", exception);
        }
    }

    private record UrlIdentity(
            String scheme,
            String userInfo,
            String host,
            String authorityWithoutParsedHost,
            int port,
            String path,
            String query,
            String opaqueSchemeSpecificPart)
    {
    }
}
