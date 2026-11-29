package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.List;
/**
 * Page of village draft results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 */
public record VillageDraftPageResponse(List<VillageDraftSummaryResponse> content, int page, int size,
        long totalElements, int totalPages) {}
