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
        StaffRole role
)
{
    @AssertTrue(message = "The from timestamp must be at or before the to timestamp.")
    public boolean isDateRangeValid()
    {
        return from == null || to == null || !from.isAfter(to);
    }

    public record Pagination(
            @Min(0) @Max(Pagination.MAX_PAGE) Integer page,
            @Min(1) @Max(100) Integer size
    )
    {
        public static final int MAX_PAGE = 10000;

        public Pagination
        {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    public record ExportOptions(
            @Pattern(regexp = ExportOptions.FORMAT, message = "The export format must be xlsx.") String format
    )
    {
        public static final String FORMAT = "xlsx";

        public ExportOptions
        {
            format = format == null ? FORMAT : format;
        }
    }
}
