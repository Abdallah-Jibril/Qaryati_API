package ps.qaryati.api.administration.village.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;

/**
 * Validated input for update village administrative status.
 *
 * @param status the status used for validation or filtering
 * @param reason the reason recorded for the action
 */
public record UpdateVillageAdministrativeStatusRequest(
        @NotNull AdministrativeStatus status,
        @NotBlank @Size(max = 500) String reason
)
{
}
