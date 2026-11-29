package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.*;
/**
 * Filters and pagination for village draft search queries.
 *
 * @param villageId the village ID
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 */
public record VillageDraftSearchRequest(UUID villageId, @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size)
{
    /**
     * Creates a village draft search request from the supplied values.
     *
     * @param villageId the village ID
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public VillageDraftSearchRequest { page = page == null ? 0 : page; size = size == null ? 20 : size; }
}
