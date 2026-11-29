package ps.qaryati.api.visitor.geography.village.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageTimelineResponse;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageTimelineResponse.Event;
import ps.qaryati.api.visitor.geography.village.application.VillageTimelineService;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Returns chronological historical events for a published village, including approximate years and ranges. */
@RestController
@RequiredArgsConstructor
public class VillageTimelineController
{
    private static final String VILLAGE_PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), VillageController.class)
            .build().toUriString();
    private static final String TIMELINE_SEGMENT = "timeline";

    private final VillageTimelineService timelines;

    /**
     * Returns a published village’s historical events in chronological order.
     *
     * @param villageId the village ID
     * @return the resulting village timeline response
     */
    @GetMapping(value = "/api/v1/geography/villages/{villageId}/" + TIMELINE_SEGMENT,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public VillageTimelineResponse getPublishedVillageTimeline(@PathVariable UUID villageId)
    {
        List<Event> events = timelines.timeline(villageId);
        UriComponentsBuilder village = UriComponentsBuilder.fromPath(VILLAGE_PATH).pathSegment(villageId.toString());
        String details = village.build().toUriString();
        String self = village.pathSegment(TIMELINE_SEGMENT).build().toUriString();
        return new VillageTimelineResponse(villageId, events, Map.of(
                "self", new ApiLink(self, HttpMethod.GET.name()),
                "village", new ApiLink(details, HttpMethod.GET.name())
        ));
    }
}
