package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Validated input for update staff account status.
 *
 * @param status the status used for validation or filtering
 */
public record UpdateStaffAccountStatusRequest(
        @NotNull(message = "Status is required.")
        @Pattern(
                regexp = "ACTIVE|SUSPENDED|DISABLED",
                message = "Status must be ACTIVE, SUSPENDED, or DISABLED."
        )
        String status
)
{
}
