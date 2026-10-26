package ps.qaryati.api.administration.staffuser.api.dto;

import java.util.List;

public record StaffUserPageResponse(
        List<StaffUserSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages
)
{
}