package ps.qaryati.api.geography.village.api;

import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.geography.village.api.dto.NearbyVillageRequest;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public final class VillageNavigation
{
    private static final String VILLAGES_PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), VillageController.class)
            .build().toUriString();

    private VillageNavigation()
    {
    }

    public static ApiLink details(UUID villageId)
    {
        String href = UriComponentsBuilder.fromPath(VILLAGES_PATH)
                .path(VillageController.DETAILS_PATH).buildAndExpand(villageId).toUriString();
        return new ApiLink(href, "GET");
    }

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
