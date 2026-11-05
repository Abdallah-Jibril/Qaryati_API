package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.time.Instant;
import java.util.*;
public record VillageDraftResponse(UUID requestId, UUID villageId, String status, long version,
        List<ContentChangeResponse> changes, Instant createdAt, Instant updatedAt) {}
