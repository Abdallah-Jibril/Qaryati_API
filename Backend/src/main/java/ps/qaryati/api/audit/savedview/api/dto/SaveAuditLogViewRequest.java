package ps.qaryati.api.audit.savedview.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Creates or replaces a named audit-log saved view.
 *
 * @param name required Revisor-local display name
 * @param filters required audit-log filters, which may contain no individual filter
 */
public record SaveAuditLogViewRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Valid AuditLogSavedViewFilters filters)
{
    /** Trims the name before validation, duplicate detection, and persistence. */
    public SaveAuditLogViewRequest
    {
        if (name != null) name = name.strip();
    }
}
