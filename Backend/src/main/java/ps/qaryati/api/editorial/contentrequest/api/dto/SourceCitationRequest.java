package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.*;
public record SourceCitationRequest(@NotNull UUID sourceId, @Size(max = 50) String pageNumber,
        @Size(max = 200) String sectionName, String referenceNote)
{

    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String name, Object value)
    {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
