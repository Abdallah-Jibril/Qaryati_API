package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.List;
public record VillageDraftPageResponse(List<VillageDraftSummaryResponse> content, int page, int size,
        long totalElements, int totalPages) {}
