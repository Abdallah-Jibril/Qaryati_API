package ps.qaryati.api.audit.api.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.time.Instant;
import java.util.UUID;

/**
 * Audit filters for actions, time range, actor, staff role, and village.
 *
 * @param action the action supplied to this operation
 * @param villageId the village ID
 * @param from the inclusive lower bound
 * @param to the inclusive upper bound
 * @param actorId the staff member whose action is recorded
 * @param role the role supplied to this operation
 */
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
    /**
     * Checks whether date range valid applies to the audit log search.
     *
     * @return whether the stated condition holds
     */
    @AssertTrue(message = "The from timestamp must be at or before the to timestamp.")
    public boolean isDateRangeValid()
    {
        return from == null || to == null || !from.isAfter(to);
    }

    /**
     * Page and size options for the JSON audit listing.
     *
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     */
    public record Pagination(
            @Min(0) @Max(Pagination.MAX_PAGE) Integer page,
            @Min(1) @Max(100) Integer size
    )
    {
        public static final int MAX_PAGE = 10000;

        /**
         * Creates a pagination with its required collaborators or values.
         *
         * @param page the zero-based page index
         * @param size the maximum number of items per page
         */
        public Pagination
        {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }
    }

    /**
     * Workbook format options for the audit export.
     *
     * @param format the format supplied to this operation
     */
    public record ExportOptions(
            @Pattern(regexp = ExportOptions.FORMAT, message = "The export format must be xlsx.") String format
    )
    {
        public static final String FORMAT = "xlsx";

        /**
         * Creates an export options with its required collaborators or values.
         *
         * @param format the format supplied to this operation
         */
        public ExportOptions
        {
            format = format == null ? FORMAT : format;
        }
    }
}
