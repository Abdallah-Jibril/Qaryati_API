package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

public record StaffUserPageResponse(
        List<StaffUserSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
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

    public StaffUserPageResponse withLinks(Map<String, ApiLink> pageLinks)
    {
        return new StaffUserPageResponse(content, page, size, totalElements, totalPages, Map.copyOf(pageLinks));
    }
}
