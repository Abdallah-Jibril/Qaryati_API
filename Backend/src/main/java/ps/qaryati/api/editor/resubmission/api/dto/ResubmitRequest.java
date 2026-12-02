package ps.qaryati.api.editor.resubmission.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

/** Current request version and selected eligible Revisor for a new review cycle. */
public record ResubmitRequest(@NotNull @PositiveOrZero Long expectedVersion,
                              @NotNull UUID revisorId)
{
    /** Rejects preliminary PDF fields that are not part of the agreed persistence contract. */
    @com.fasterxml.jackson.annotation.JsonAnySetter
    public void rejectUnknown(String name, Object value)
    {
        throw new IllegalArgumentException("Unknown field: " + name);
    }
}
