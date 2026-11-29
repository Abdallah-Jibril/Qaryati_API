package ps.qaryati.api.administration.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

/**
 * API representation of village administrative status.
 *
 * @param villageId the village ID
 * @param previousStatus the previous status supplied to this operation
 * @param currentStatus the current status supplied to this operation
 * @param links the links supplied to this operation
 */
public record VillageAdministrativeStatusResponse(
        UUID villageId,
        String previousStatus,
        AdministrativeStatus currentStatus,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
