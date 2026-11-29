package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

/**
 * Page of staff user results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param links the links supplied to this operation
 */
public record StaffUserPageResponse(
        List<StaffUserSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    /**
     * Creates a staff user page response from the supplied values.
     *
     * @param content the content included in this operation
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @param totalElements the number of records that match the current filters
     * @param totalPages the number of pages for the current filters
     */
    public StaffUserPageResponse(
            List<StaffUserSummaryResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    )
    {
        this(content, page, size, totalElements, totalPages, Map.of());
    }

    /**
     * Returns the staff user page with the supplied links.
     *
     * @param pageLinks the page links supplied to this operation
     * @return the resulting staff user page response
     */
    public StaffUserPageResponse withLinks(Map<String, ApiLink> pageLinks)
    {
        return new StaffUserPageResponse(content, page, size, totalElements, totalPages, Map.copyOf(pageLinks));
    }
}
