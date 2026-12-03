package ps.qaryati.api.audit.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.audit.domain.AuditLogEntry;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;

/**
 * Page of audit log results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param links the links supplied to this operation
 */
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
