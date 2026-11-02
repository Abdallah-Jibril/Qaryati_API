package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.time.Instant;
import java.util.UUID;
public record VillageDraftSummaryResponse(UUID requestId, UUID villageId, String status, long version,
        Instant createdAt, Instant updatedAt) {}
