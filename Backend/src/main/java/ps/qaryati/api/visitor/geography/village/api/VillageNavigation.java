package ps.qaryati.api.visitor.geography.village.api;

import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.visitor.geography.village.api.dto.NearbyVillageRequest;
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
     * @return the relative timeline link
     */
    public static ApiLink timeline(UUID villageId)
    {
        String href = MvcUriComponentsBuilder.fromMethodName(UriComponentsBuilder.newInstance(),
                VillageTimelineController.class, "getPublishedVillageTimeline", villageId)
                .build().toUriString();
        return new ApiLink(href, "GET");
    }

    /**
     * Links to the public catalog, optionally filtered by governorate.
     *
     * @param governorateId the governorate to filter by, or {@code null} for all governorates
     * @return the relative catalog link
     */
    public static ApiLink catalog(UUID governorateId)
    {
        return new ApiLink(catalogUri(governorateId).build().toUriString(), "GET");
    }

    /**
     * Starts a catalog URI and applies the optional governorate filter.
     *
     * @param governorateId the governorate to filter by, or {@code null} for all governorates
     * @return the builder for the relative catalog URI
     */
    private static UriComponentsBuilder catalogUri(UUID governorateId)
    {
        UriComponentsBuilder uri = UriComponentsBuilder.fromPath(VILLAGES_PATH);
        if (governorateId != null) {
            uri.queryParam("governorateId", governorateId);
        }
        return uri;
    }

    /**
     * Links to a catalog page with the supplied name and governorate filters.
     *
     * @param name the optional village search term
     * @param governorateId the optional governorate filter
     * @param page the zero-based page index
     * @param size the requested page size
     * @return the relative catalog page link
     */
    static ApiLink catalogPage(String name, UUID governorateId, int page, int size)
    {
        UriComponentsBuilder uri = catalogUri(governorateId)
                .queryParam("page", page).queryParam("size", size);
        if (name != null) {
            uri.queryParam("name", "{name}");
        }
        return new ApiLink(uri.encode().buildAndExpand(name == null ? Map.of() : Map.of("name", name))
                .toUriString(), "GET");
    }

    /**
     * Builds a proximity-search page link that preserves the center and radius.
     *
     * @param request the validated search origin, radius, and page size
     * @param page the zero-based page index
     * @return the relative proximity-search page link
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
