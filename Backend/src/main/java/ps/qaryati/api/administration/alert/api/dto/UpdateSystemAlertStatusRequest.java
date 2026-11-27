package ps.qaryati.api.administration.alert.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.administration.alert.domain.SystemAlert;

public record UpdateSystemAlertStatusRequest(
        @NotNull SystemAlert.Status status,
        SystemAlert.ResolutionAction resolutionAction,
        @Size(max = 500) String resolutionNote
)
{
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
