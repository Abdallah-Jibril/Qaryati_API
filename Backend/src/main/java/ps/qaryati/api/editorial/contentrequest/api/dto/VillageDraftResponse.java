package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.time.Instant;
import java.util.*;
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
 */
public record VillageDraftResponse(UUID requestId, UUID villageId, String status, long version,
        List<ContentChangeResponse> changes, Instant createdAt, Instant updatedAt) {}
