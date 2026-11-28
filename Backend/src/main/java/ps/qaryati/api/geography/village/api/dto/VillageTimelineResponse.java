package ps.qaryati.api.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record VillageTimelineResponse(
        UUID villageId,
        List<Event> events,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    public record Event(
            UUID id,
            String title,
            String description,
            int startYear,
            Integer endYear,
            String datePrecision
    )
    {
    }
}
