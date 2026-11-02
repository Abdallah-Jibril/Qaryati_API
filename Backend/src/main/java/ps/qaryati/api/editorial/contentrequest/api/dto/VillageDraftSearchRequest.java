package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.*;
public record VillageDraftSearchRequest(UUID villageId, @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size)
{
    public VillageDraftSearchRequest { page = page == null ? 0 : page; size = size == null ? 20 : size; }
}
