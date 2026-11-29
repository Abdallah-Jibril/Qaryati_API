package ps.qaryati.api.administration.alert.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.administration.alert.domain.SystemAlert;

/**
 * Validated input for update system alert status.
 *
 * @param status the status used for validation or filtering
 * @param resolutionAction the resolution action supplied to this operation
 * @param resolutionNote the resolution note supplied to this operation
 */
public record UpdateSystemAlertStatusRequest(
        @NotNull SystemAlert.Status status,
        SystemAlert.ResolutionAction resolutionAction,
        @Size(max = 500) String resolutionNote
)
{
    /**
     * Checks whether resolution valid applies to the update system alert status.
     *
     * @return whether the stated condition holds
     */
    @JsonIgnore
    @AssertTrue(message = "Closing an alert requires a resolution action and a nonblank note. Other updates cannot include a resolution.")
    public boolean isResolutionValid()
    {
        if (status == SystemAlert.Status.CLOSED)
        {
            return resolutionAction != null && resolutionNote != null && !resolutionNote.isBlank();
        }
        return resolutionAction == null && resolutionNote == null;
    }
}
