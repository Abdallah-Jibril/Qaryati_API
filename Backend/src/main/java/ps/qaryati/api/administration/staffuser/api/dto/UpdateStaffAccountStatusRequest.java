package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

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
