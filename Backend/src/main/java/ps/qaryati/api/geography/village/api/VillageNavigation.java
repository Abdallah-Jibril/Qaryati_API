package ps.qaryati.api.geography.village.api;

import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.geography.village.api.dto.NearbyVillageRequest;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Builds relative routes for published village details, timelines, and catalog searches. */
public final class VillageNavigation
{
    private static final String VILLAGES_PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), VillageController.class)
            .build().toUriString();

    /** Initializes a village navigation. */
    private VillageNavigation()
    {
    }

    /**
     * Builds the public detail link for the village.
     *
     * @param villageId the village ID
     * @return the applicable relative navigation link or links
     */
    public static ApiLink details(UUID villageId)
    {
        String href = UriComponentsBuilder.fromPath(VILLAGES_PATH)
                .path(VillageController.DETAILS_PATH).buildAndExpand(villageId).toUriString();
        return new ApiLink(href, "GET");
    }

    /**
     * Builds the historical timeline link for the village.
     *
     * @param villageId the village ID
     * @return the applicable relative navigation link or links
     */
    public static ApiLink timeline(UUID villageId)
    {
        String href = UriComponentsBuilder.fromPath(details(villageId).href())
                .pathSegment(VillageTimelineController.TIMELINE_SEGMENT).build().toUriString();
        return new ApiLink(href, HttpMethod.GET.name());
    }

    /**
     * Builds a catalog page link with the supplied name and governorate filters.
     *
     * @param name the name used for lookup or display
     * @param governorateId the governorate ID used to scope the operation
     * @param page the zero-based page index
     * @param size the maximum number of items per page
     * @return the applicable relative navigation link or links
     */
    public static ApiLink list(String name, UUID governorateId, int page, int size)
    {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath(VILLAGES_PATH);
        if (name != null)
        {
            uri.queryParam("name", "{name}");
        }
        if (governorateId != null)
        {
            uri.queryParam("governorateId", governorateId);
        }
        String href = uri.queryParam("page", page).queryParam("size", size).encode()
                .buildAndExpand(name == null ? Map.of() : Map.of("name", name)).toUriString();
        return new ApiLink(href, HttpMethod.GET.name());
    }

    /**
     * Builds a proximity-search page link that preserves the center and radius.
     *
     * @param request the request values validated before applying the operation
     * @param page the zero-based page index
     * @return the applicable relative navigation link or links
     */
    public static ApiLink nearby(NearbyVillageRequest request, int page)
    {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath(VILLAGES_PATH).path(VillageController.NEARBY_PATH);
        Map<String, BigDecimal> queryValues;
        if (request.villageId() == null) {
            uri.queryParam("latitude", "{latitude}").queryParam("longitude", "{longitude}");
            queryValues = Map.of("latitude", request.latitude(), "longitude", request.longitude(), "radius", request.radiusKm());
        } else {
            uri.queryParam("villageId", request.villageId());
            queryValues = Map.of("radius", request.radiusKm());
        }
        String href = uri
                .queryParam("radiusKm", "{radius}")
                .queryParam("page", page)
                .queryParam("size", request.size())
                .encode()
                .buildAndExpand(queryValues)
                .toUriString();
        return new ApiLink(href, "GET");
    }
}
