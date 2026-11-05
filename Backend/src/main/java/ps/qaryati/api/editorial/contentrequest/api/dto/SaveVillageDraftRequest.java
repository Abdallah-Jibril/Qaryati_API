package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
public record SaveVillageDraftRequest(UUID requestId, @Min(0) Long expectedVersion,
        @Size(max = 500) List<@NotNull @Valid VillageChangeRequest> changes)
{
    public SaveVillageDraftRequest { changes = changes == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(changes)); }

    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String name, Object value)
    {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
