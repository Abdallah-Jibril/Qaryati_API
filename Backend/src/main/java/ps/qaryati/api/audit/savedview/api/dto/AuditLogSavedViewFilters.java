package ps.qaryati.api.audit.savedview.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;

import java.time.Instant;
import java.util.UUID;

/**
 * Revisor-safe subset of the existing audit-log filters.
 *
 * @param action optional uppercase audit action code
 * @param villageId optional village identifier
 * @param from optional inclusive lower timestamp
 * @param to optional inclusive upper timestamp
 */
public record AuditLogSavedViewFilters(
        @Pattern(regexp = "[A-Z][A-Z\\d_]{0,59}", message = "Provide an uppercase audit action code.")
        String action,
        UUID villageId,
        Instant from,
        Instant to)
{
    /** Ensures the saved timestamp bounds can be applied to AuditLogSearchRequest. */
    @AssertTrue(message = "The from timestamp must be at or before the to timestamp.")
    public boolean isDateRangeValid()
    {
        return from == null || to == null || !from.isAfter(to);
    }
}
