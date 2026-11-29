package ps.qaryati.api.visitor.geography.village.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

/**
 * Public village catalog results with pagination metadata and navigation links.
 *
 * @param content the published villages on the current page
 * @param pageable the requested pagination and sort settings
 * @param totalElements the number of matching villages across all pages
 * @param totalPages the number of pages of matching villages
 * @param last whether this is the last available page
 * @param size the requested page size
 * @param number the zero-based current page index
 * @param sort the sort applied to the results
 * @param numberOfElements the number of villages on this page
 * @param first whether this is the first page
 * @param empty whether this page contains no villages
 * @param links the available catalog navigation links
 */
public record VillageCatalogPage(
        List<VillageSummaryResponse> content,
        Pageable pageable,
        long totalElements,
        int totalPages,
        boolean last,
        int size,
        int number,
        Sort sort,
        int numberOfElements,
        boolean first,
        boolean empty,
        @JsonProperty("_links") Map<String, ApiLink> links
) {

    /**
     * Converts the query results into the public catalog response.
     *
     * @param page the query results with pagination metadata
     * @param links the navigation links for the current request
     */
    VillageCatalogPage(Page<VillageSummaryResponse> page, Map<String, ApiLink> links) {
        this(page.getContent(), page.getPageable(), page.getTotalElements(), page.getTotalPages(),
                page.isLast(), page.getSize(), page.getNumber(), page.getSort(), page.getNumberOfElements(),
                page.isFirst(), page.isEmpty(), Map.copyOf(links));
    }
}
