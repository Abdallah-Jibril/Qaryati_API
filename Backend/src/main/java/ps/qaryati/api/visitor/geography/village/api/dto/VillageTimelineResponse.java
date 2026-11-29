package ps.qaryati.api.visitor.geography.village.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * API representation of village timeline.
 *
 * @param villageId the village ID
 * @param events the events included in this operation
 * @param links the links supplied to this operation
 */
public record VillageTimelineResponse(
        UUID villageId,
        List<Event> events,
        @JsonProperty("_links") Map<String, ApiLink> links
)
{
    /**
     * Historical event with its supported date precision and optional ending year.
     *
     * @param id the identifier of the requested record
     * @param title the title supplied to this operation
     * @param description the description supplied to this operation
     * @param startYear the start year supplied to this operation
     * @param endYear the end year supplied to this operation
     * @param datePrecision the date precision supplied to this operation
     */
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
