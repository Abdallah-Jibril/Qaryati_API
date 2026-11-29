package ps.qaryati.api.geography.village.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ps.qaryati.api.geography.village.api.dto.NearbyVillagePageResponse;
import ps.qaryati.api.geography.village.api.dto.NearbyVillageRequest;
import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.shared.web.ApiLink;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static ps.qaryati.api.geography.village.application.VillageQueryService.DEFAULT_PAGE_SIZE;

@Validated
@RestController
@RequestMapping("/api/v1/geography/villages")
public class VillageController {

    static final String DETAILS_PATH = "/{id}";
    static final String NEARBY_PATH = "/nearby";

    private final VillageQueryService villageQueryService;

    public VillageController(VillageQueryService villageQueryService) {
        this.villageQueryService = villageQueryService;
    }

    // =========================================================
    // 1. List, Search, Filter and Paginate Published Villages
    // PR #8
    // =========================================================

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Page<VillageSummaryResponse>> listPublishedVillages(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) UUID governorateId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) @Min(1) @Max(100) int size
    ) {

        Page<VillageSummaryResponse> villages =
                villageQueryService.searchPublishedVillages(
                        name,
                        governorateId,
                        page,
                        size
                );

        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", VillageNavigation.catalogPage(name, governorateId, page, size));
        if (villages.hasPrevious()) {
            links.put("prev", VillageNavigation.catalogPage(name, governorateId, page - 1, size));
        }
        if (villages.hasNext()) {
            links.put("next", VillageNavigation.catalogPage(name, governorateId, page + 1, size));
        }
        return ResponseEntity.ok(new VillageCatalogPage(villages, links));
    }

    // =========================================================
    // 2. Get Published Village Details by ID
    // PR #10
    // =========================================================

    @GetMapping(value = DETAILS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VillageDetailsResponse> getPublishedVillageById(
            @PathVariable UUID id
    ) {

        VillageDetailsResponse village =
                villageQueryService.getPublishedVillageById(id);

        return ResponseEntity.ok(village);
    }

    @GetMapping(value = NEARBY_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NearbyVillagePageResponse> findNearbyVillages(@Valid @ModelAttribute NearbyVillageRequest request) {
        Page<VillageQueryService.NearbyVillage> page = villageQueryService.findNearbyVillages(request);
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", VillageNavigation.nearby(request, page.getNumber()));
        if (page.hasPrevious()) {
            links.put("prev", VillageNavigation.nearby(request, page.getNumber() - 1));
        }
        if (page.getNumber() < page.getTotalPages() - 1) {
            links.put("next", VillageNavigation.nearby(request, page.getNumber() + 1));
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new NearbyVillagePageResponse(
                page.map(VillageController::nearbyItem).getContent(),
                page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages(), links
        ));
    }

    private static NearbyVillagePageResponse.Item nearbyItem(VillageQueryService.NearbyVillage nearby) {
        Village village = nearby.village();
        return new NearbyVillagePageResponse.Item(
                village.getId(), village.getArabicName(), village.getEnglishName(), village.getGovernorateId(),
                village.getLatitude(), village.getLongitude(),
                BigDecimal.valueOf(nearby.distanceKm()).setScale(3, RoundingMode.HALF_UP),
                Map.of("self", VillageNavigation.details(village.getId()))
        );
    }
}
