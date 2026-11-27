package ps.qaryati.api.audit.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.time.Instant;
import java.util.UUID;

public record AuditLogSearchRequest(
        @Pattern(regexp = "[A-Z][A-Z\\d_]{0,59}", message = "Provide an uppercase audit action code.")
        String action,
        UUID villageId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        Instant from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        Instant to,
        UUID actorId,
        StaffRole role,
        @Min(0) @Max(AuditLogSearchRequest.MAX_PAGE) Integer page,
        @Min(1) @Max(100) Integer size
)
{
    public static final int MAX_PAGE = 10000;

    public AuditLogSearchRequest
    {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }

    @AssertTrue(message = "The from timestamp must be at or before the to timestamp.")
    public boolean isDateRangeValid()
    {
        return from == null || to == null || !from.isAfter(to);
    }
}
