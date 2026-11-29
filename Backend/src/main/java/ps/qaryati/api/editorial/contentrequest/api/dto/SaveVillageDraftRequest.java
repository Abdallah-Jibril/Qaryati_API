package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
/**
 * Validated input for save village draft.
 *
 * @param requestId the content request ID
 * @param expectedVersion the version returned by the most recent draft read
 * @param changes the changes included in this operation
 */
public record SaveVillageDraftRequest(UUID requestId, @Min(0) Long expectedVersion,
        @Size(max = 500) List<@NotNull @Valid VillageChangeRequest> changes)
{
    /**
     * Creates a save village draft request from the supplied values.
     *
     * @param requestId the content request ID
     * @param expectedVersion the version returned by the most recent draft read
     * @param changes the changes included in this operation
     */
    public SaveVillageDraftRequest { changes = changes == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(changes)); }

    /**
     * Rejects unknown during the save village draft operation.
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
