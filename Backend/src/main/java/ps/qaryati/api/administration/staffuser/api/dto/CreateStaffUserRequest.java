package ps.qaryati.api.administration.staffuser.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.security.authentication.domain.StaffRole;

/**
 * Validated input for create staff user.
 *
 * @param fullName the full name supplied to this operation
 * @param email the email supplied to this operation
 * @param role the role supplied to this operation
 */
public record CreateStaffUserRequest(

        @NotBlank(message = "Full name is required.")
        @Size(
                max = 70,
                message = "Full name must not exceed 70 characters."
        )
        String fullName,

        @NotBlank(message = "Email is required.")
        @Email(message = "Email must be a valid email address.")
        @Size(
                max = 100,
                message = "Email must not exceed 100 characters."
        )
        String email,

        @NotNull(message = "Role is required.")
        StaffRole role
)
{
}