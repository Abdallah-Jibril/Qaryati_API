package ps.qaryati.api.administration.alert.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record SystemAlertPageResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    public record Item(
            UUID id,
            UUID userId,
            SystemAlert.Type type,
            SystemAlert.Status status,
            SystemAlert.Severity severity,
            int count,
            Instant createdAt,
            @JsonProperty("_links") Map<String, ApiLink> links
    )
    {
    }
}
