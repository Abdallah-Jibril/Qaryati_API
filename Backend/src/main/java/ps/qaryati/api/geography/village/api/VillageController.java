package ps.qaryati.api.geography.village.api;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/geography/villages")
public class VillageController {

    private final VillageQueryService villageQueryService;

    public VillageController(VillageQueryService villageQueryService) {
        this.villageQueryService = villageQueryService;
    }

    // Existing API: Get all published villages
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<VillageSummaryResponse>> listPublishedVillages() {

        List<VillageSummaryResponse> villages =
                villageQueryService.listPublishedVillages();

        return ResponseEntity.ok(villages);
    }

    // New API: Get published village details by ID
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VillageDetailsResponse> getPublishedVillageById(
            @PathVariable UUID id) {

        VillageDetailsResponse village =
                villageQueryService.getPublishedVillageById(id);

        return ResponseEntity.ok(village);
    }
}