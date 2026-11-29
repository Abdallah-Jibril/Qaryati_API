package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validated input for staff account unlock.
 *
 * @param reason the reason recorded for the action
 */
public record StaffAccountUnlockRequest(
        @NotBlank(message = "An unlock reason is required.")
        @Size(max = 500, message = "The unlock reason must not exceed 500 characters.")
        String reason
)
{
}
