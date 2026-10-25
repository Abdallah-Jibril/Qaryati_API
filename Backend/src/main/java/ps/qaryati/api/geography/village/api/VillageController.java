package ps.qaryati.api.geography.village.api;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/geography/villages")
public class VillageController
{
    private final VillageQueryService villageQueryService;

    public VillageController(VillageQueryService villageQueryService)
    {
        this.villageQueryService = villageQueryService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<VillageSummaryResponse>> listPublishedVillages()
    {
        List<VillageSummaryResponse> villages =
                villageQueryService.listPublishedVillages();

        return ResponseEntity.ok(villages);
    }
}