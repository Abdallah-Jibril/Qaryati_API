package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;

/**
 * Filters and pagination for staff user search queries.
 *
 * @param search the filters and pagination selected by the caller
 * @param role the role supplied to this operation
 * @param status the status used for validation or filtering
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 */
public record StaffUserSearchRequest(
        @Size(max = 100)
        String search,

        StaffRole role,

        AccountStatus status,

        @Min(0)
        @Max(10000)
        Integer page,

        @Min(1)
        @Max(100)
        Integer size
)
{
    /**
     * Creates a staff user search request from the supplied values.
     *
     * @param search the filters and pagination selected by the caller
     * @param role the role supplied to this operation
     * @param status the status used for validation or filtering
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public StaffUserSearchRequest
    {
        search = search == null ? null : search.trim();

        if (search != null && search.isEmpty())
        {
            search = null;
        }

        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}