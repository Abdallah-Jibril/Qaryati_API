package ps.qaryati.api.editor.villagedraft.api.dto;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;
/**
 * API representation of village draft summary.
 *
 * @param requestId the content request ID
 * @param villageId the village ID
 * @param status the status used for validation or filtering
 * @param version the record version used for optimistic concurrency
 * @param createdAt the created at supplied to this operation
 * @param updatedAt the updated at supplied to this operation
 * @param village the basic village information for this draft
 */
public record VillageDraftSummaryResponse(UUID requestId, UUID villageId, String status, long version,
        Instant createdAt, Instant updatedAt, @JsonInclude(JsonInclude.Include.NON_NULL) VillageDraftContext village)
{
    /** Creates a summary when no village context is supplied. */
    public VillageDraftSummaryResponse(UUID requestId, UUID villageId, String status, long version,
            Instant createdAt, Instant updatedAt)
    {
        this(requestId, villageId, status, version, createdAt, updatedAt, null);
    }
}
