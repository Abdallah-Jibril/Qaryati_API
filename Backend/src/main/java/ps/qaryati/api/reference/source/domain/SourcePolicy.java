package ps.qaryati.api.reference.source.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Objects;

/** Normalizes source fields and derives the URL identity used for duplicate detection. */
public final class SourcePolicy
{
    /** Initializes a source policy. */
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

        return normalizeText(value);
    }

    /**
     * Normalizes text for the source operation.
     *
     * @param value the value to convert or validate
     * @return the normalize text value
     */
    private static String normalizeText(String value)
    {
        return value.trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    /**
     * Derives the normalized identity used to compare two source URLs.
     *
     * @param url the URL supplied to this operation
     * @return the resulting URL identity
     */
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

    /**
     * Normalized parts used to compare two source URLs.
     *
     * @param scheme the scheme supplied to this operation
     * @param userInfo the user info supplied to this operation
     * @param host the host supplied to this operation
     * @param authorityWithoutParsedHost the authority without parsed host supplied to this operation
     * @param port the port supplied to this operation
     * @param path the path supplied to this operation
     * @param query the query supplied to this operation
     * @param opaqueSchemeSpecificPart the opaque scheme specific part supplied to this operation
     */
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
