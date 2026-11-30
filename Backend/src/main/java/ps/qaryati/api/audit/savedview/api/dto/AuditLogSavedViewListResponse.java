package ps.qaryati.api.audit.savedview.api.dto;

import java.util.List;

/** All saved audit-log views owned by the authenticated Revisor. */
public record AuditLogSavedViewListResponse(List<AuditLogSavedViewResponse> content)
{
    /** Prevents callers from mutating the returned collection. */
    public AuditLogSavedViewListResponse
    {
        content = List.copyOf(content);
    }
}
