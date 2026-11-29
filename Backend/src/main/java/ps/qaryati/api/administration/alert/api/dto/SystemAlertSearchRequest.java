package ps.qaryati.api.administration.alert.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.administration.alert.domain.SystemAlert;

import java.util.UUID;

/**
 * Filters and pagination for system alert search queries.
 *
 * @param type the type supplied to this operation
 * @param status the status used for validation or filtering
 * @param userId the target staff account ID
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 */
public record SystemAlertSearchRequest(
        SystemAlert.Type type,
        SystemAlert.Status status,
        UUID userId,
        @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size
)
{
    /**
     * Creates a system alert search request from the supplied values.
     *
     * @param type the type supplied to this operation
     * @param status the status used for validation or filtering
     * @param userId the target staff account ID
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public SystemAlertSearchRequest
    {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
