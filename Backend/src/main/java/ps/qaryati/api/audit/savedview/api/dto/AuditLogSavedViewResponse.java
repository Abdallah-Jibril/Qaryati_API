package ps.qaryati.api.audit.savedview.api.dto;

import java.time.Instant;
import java.util.UUID;

/** A Revisor-owned audit-log saved view. */
public record AuditLogSavedViewResponse(
        UUID id,
        String name,
        AuditLogSavedViewFilters filters,
        Instant createdAt,
        Instant updatedAt) {}
