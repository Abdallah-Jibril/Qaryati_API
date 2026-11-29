package ps.qaryati.api.shared.web;

import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntFunction;

/** Builds relative links to existing MVC routes and valid pages of a collection. */
public final class ApiNavigation
{
    /** Initializes an API navigation. */
    private ApiNavigation() {}

    /**
     * Builds the route used by the API navigation response.
     *
     * @param controller the controller supplied to this operation
     * @return the resulting uri components builder
     */
    public static UriComponentsBuilder route(Class<?> controller)
    {
        return MvcUriComponentsBuilder.fromController(UriComponentsBuilder.newInstance(), controller);
    }

    /**
     * Creates a relative GET link from the supplied route and query parameters.
     *
     * @param route the uri components builder used by this component
     * @return the applicable relative navigation link or links
     */
    public static ApiLink get(UriComponentsBuilder route)
    {
        return new ApiLink(route.encode().build().toUriString(), HttpMethod.GET.name());
    }

    /**
     * Creates a GET link for a resource identified by UUID under its controller route.
     *
     * @param controller the controller supplied to this operation
     * @param id the identifier of the requested record
     * @return the applicable relative navigation link or links
     */
    public static ApiLink item(Class<?> controller, UUID id)
    {
        return get(route(controller).pathSegment(id.toString()));
    }

    /**
     * Builds the current page link and the neighboring links allowed by the pagination limits.
     *
     * @param page the zero-based page index
     * @param totalPages the number of pages for the current filters
     * @param maximumPage the maximum page supplied to this operation
     * @param link the link supplied to this operation
     * @return the applicable relative navigation link or links
     */
    public static Map<String, ApiLink> pages(int page, int totalPages, int maximumPage, IntFunction<ApiLink> link)
    {
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", link.apply(page));
        if (page > 0)
        {
            links.put("prev", link.apply(page - 1));
        }
        if (page < maximumPage && page < totalPages - 1)
        {
            links.put("next", link.apply(page + 1));
        }
        return links;
    }

    /**
     * Formats a navigation link as an HTTP Link header value.
     *
     * @param link the link supplied to this operation
     * @param relation the relation supplied to this operation
     * @return the header value
     */
    public static String header(ApiLink link, String relation)
    {
        return "<" + link.href() + ">; rel=\"" + relation + "\"";
    }
}
