package ps.qaryati.api.administration.staffuser.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateStaffUserRequest(

        @Pattern(regexp = "(?s).*\\P{javaWhitespace}.*", message = "Full name must not be blank.")
        @Size(max = 70, message = "Full name must not exceed 70 characters.")
        String fullName,

        @Email(message = "Email must be a valid email address.")
        @Size(min = 1, max = 100, message = "Email must contain between 1 and 100 characters.")
        String email
)
{
    @JsonIgnore
    @AssertTrue(message = "Provide a full name or an email address to update.")
    public boolean isUpdateProvided()
    {
        return fullName != null || email != null;
    }
}
