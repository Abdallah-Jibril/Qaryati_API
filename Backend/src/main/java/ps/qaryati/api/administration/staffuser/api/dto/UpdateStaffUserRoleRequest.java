package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Validated input for update staff user role.
 *
 * @param role the role supplied to this operation
 */
public record UpdateStaffUserRoleRequest(
        @NotNull(message = "Role is required.")
        @Pattern(
                regexp = "ADMIN|EDITOR|REVISOR",
                message = "Role must be ADMIN, EDITOR, or REVISOR."
        )
        String role
)
{
}
