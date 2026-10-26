package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;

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