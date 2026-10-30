package ps.qaryati.api.geography.village.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;

import java.util.UUID;

@Validated
@RestController
@RequestMapping("/api/v1/geography/villages")
public class VillageController {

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
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size
    ) {

        Page<VillageSummaryResponse> villages =
                villageQueryService.searchPublishedVillages(
                        name,
                        governorateId,
                        page,
                        size
                );

        return ResponseEntity.ok(villages);
    }

    // =========================================================
    // 2. Get Published Village Details by ID
    // PR #10
    // =========================================================

    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VillageDetailsResponse> getPublishedVillageById(
            @PathVariable UUID id
    ) {

        VillageDetailsResponse village =
                villageQueryService.getPublishedVillageById(id);

        return ResponseEntity.ok(village);
    }
}