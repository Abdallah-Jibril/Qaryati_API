package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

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
