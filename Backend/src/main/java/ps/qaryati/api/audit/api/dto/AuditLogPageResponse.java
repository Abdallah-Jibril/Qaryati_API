package ps.qaryati.api.audit.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.audit.domain.AuditLogEntry;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

public record AuditLogPageResponse(
        List<AuditLogEntry> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
