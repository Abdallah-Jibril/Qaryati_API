package ps.qaryati.api.administration.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.geography.village.domain.Village.AdministrativeStatus;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;

public record VillageAdministrativeStatusResponse(
        UUID villageId,
        String previousStatus,
        AdministrativeStatus currentStatus,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
}
