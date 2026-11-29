package ps.qaryati.api.administration.alert.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.administration.alert.domain.SystemAlert;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Page of system alert results with pagination metadata.
 *
 * @param content the content included in this operation
 * @param page the zero-based page index
 * @param size the maximum number of items per page
 * @param totalElements the number of records that match the current filters
 * @param totalPages the number of pages for the current filters
 * @param links the links supplied to this operation
 */
public record SystemAlertPageResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    /**
     * Values for item in the system alert page workflow.
     *
     * @param id the identifier of the requested record
     * @param userId the target staff account ID
     * @param type the type supplied to this operation
     * @param status the status used for validation or filtering
     * @param severity the severity supplied to this operation
     * @param count the count supplied to this operation
     * @param createdAt the created at supplied to this operation
     * @param links the links supplied to this operation
     */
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
