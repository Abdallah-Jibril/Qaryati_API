package ps.qaryati.api.shared.web;

/**
 * Values for API link.
 *
 * @param href the relative path and optional query parameters for the link
 * @param method the HTTP method for the link
 */
public record ApiLink(String href, String method)
{
}
