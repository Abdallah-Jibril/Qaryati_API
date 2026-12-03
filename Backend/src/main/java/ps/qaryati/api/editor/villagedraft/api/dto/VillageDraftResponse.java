package ps.qaryati.api.editor.villagedraft.api.dto;

import java.time.Instant;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonInclude;
/**
 * API representation of village draft.
 *
 * @param requestId the content request ID
 * @param villageId the village ID
 * @param status the status used for validation or filtering
 * @param version the record version used for optimistic concurrency
 * @param changes the changes included in this operation
 * @param createdAt the created at supplied to this operation
 * @param updatedAt the updated at supplied to this operation
 * @param village the basic village information included in draft reads
 */
public record VillageDraftResponse(UUID requestId, UUID villageId, String status, long version,
        List<ContentChangeResponse> changes, Instant createdAt, Instant updatedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) VillageDraftContext village)
{
    /** Creates the existing response for a draft write. */
    public VillageDraftResponse(UUID requestId, UUID villageId, String status, long version,
            List<ContentChangeResponse> changes, Instant createdAt, Instant updatedAt)
    {
        this(requestId, villageId, status, version, changes, createdAt, updatedAt, null);
    }
}
