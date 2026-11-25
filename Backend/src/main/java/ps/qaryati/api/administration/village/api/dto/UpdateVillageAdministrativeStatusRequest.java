package ps.qaryati.api.administration.village.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;

public record UpdateVillageAdministrativeStatusRequest(
        @NotNull AdministrativeStatus status,
        @NotBlank @Size(max = 500) String reason
)
{
}
