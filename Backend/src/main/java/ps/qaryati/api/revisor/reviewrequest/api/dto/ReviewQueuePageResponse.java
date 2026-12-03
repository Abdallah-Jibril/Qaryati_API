package ps.qaryati.api.revisor.reviewrequest.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.revisor.reviewrequest.api.RevisorReviewQueueController;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;

import java.util.List;
import java.util.Map;

/**
 * Page of review queue results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param sort the requested ordering
 */
public record ReviewQueuePageResponse(
        List<ReviewQueueItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        ReviewQueueSort sort
)
{
    /**
     * Builds navigation links for the review queue page response.
     *
     * @return the applicable relative navigation link or links
     */
    @JsonProperty("_links")
    public Map<String, ApiLink> links()
    {
        return ApiNavigation.pages(page, totalPages, RevisorReviewQueueController.MAX_PAGE,
                target -> ApiNavigation.get(ApiNavigation.route(RevisorReviewQueueController.class)
                        .queryParam("page", target).queryParam("size", size).queryParam("sort", sort)));
    }
}
