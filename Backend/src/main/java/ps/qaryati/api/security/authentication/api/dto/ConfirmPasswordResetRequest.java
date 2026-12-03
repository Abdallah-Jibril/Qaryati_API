package ps.qaryati.api.security.authentication.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Validated input for confirm password reset.
 *
 * @param email the email supplied to this operation
 * @param code the code that identifies or verifies the record
 * @param newPassword the new password supplied to this operation
 * @param confirmPassword the confirm password supplied to this operation
 */
public record ConfirmPasswordResetRequest(

        @NotBlank(message = "Email is required.")
        @Email(message = "Email must be a valid email address.")
        @Size(max = 100, message = "Email must not exceed 100 characters.")
        String email,

        @NotBlank(message = "Verification code is required.")
        @Pattern(
                regexp = "\\d{6}",
                message = "Verification code must contain exactly 6 digits."
        )
        String code,

        @NotBlank(message = "New password is required.")
        @Size(
                min = 8,
                max = 72,
                message = "New password must contain between 8 and 72 characters."
        )
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^a-zA-Z0-9\\s]).*$",
                message = "New password must contain an uppercase letter, a lowercase letter, a number, and a special character."
        )
        String newPassword,

        @NotBlank(message = "Password confirmation is required.")
        String confirmPassword
)
{
}