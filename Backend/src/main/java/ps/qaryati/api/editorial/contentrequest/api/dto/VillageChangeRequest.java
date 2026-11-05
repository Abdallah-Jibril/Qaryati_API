package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;
import ps.qaryati.api.editorial.contentrequest.domain.*;
public record VillageChangeRequest(ChangeOperation operation, @NotNull TargetType targetType,
        @NotNull UUID targetId, String fieldName, JsonNode newValue, JsonNode changeReason, JsonNode citations)
{
    public VillageChangeRequest { operation = operation == null ? ChangeOperation.UPDATE : operation; }

    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String name, Object value)
    {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
