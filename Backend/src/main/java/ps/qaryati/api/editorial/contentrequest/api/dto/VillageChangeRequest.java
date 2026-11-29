package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.JsonNode;
import ps.qaryati.api.editorial.contentrequest.domain.*;
/**
 * Validated input for village change.
 *
 * @param operation the operation supplied to this operation
 * @param targetType the target type supplied to this operation
 * @param targetId the target ID ID
 * @param fieldName the field name supplied to this operation
 * @param newValue the new value supplied to this operation
 * @param changeReason the change reason supplied to this operation
 * @param citations the citations supplied to this operation
 */
public record VillageChangeRequest(ChangeOperation operation, @NotNull TargetType targetType,
        @NotNull UUID targetId, String fieldName, JsonNode newValue, JsonNode changeReason, JsonNode citations)
{
    /**
     * Creates a village change request from the supplied values.
     *
     * @param operation the operation supplied to this operation
     * @param targetType the target type supplied to this operation
     * @param targetId the target ID ID
     * @param fieldName the field name supplied to this operation
     * @param newValue the new value supplied to this operation
     * @param changeReason the change reason supplied to this operation
     * @param citations the citations supplied to this operation
     */
    public VillageChangeRequest { operation = operation == null ? ChangeOperation.UPDATE : operation; }

    /**
     * Rejects unknown during the village change operation.
     *
     * @param name the name used for lookup or display
     * @param value the value to convert or validate
     */
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String name, Object value)
    {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
