package ps.qaryati.api.geography.governorate.api;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.geography.governorate.application.GovernorateQueryService;

import java.util.List;

@RestController
@RequestMapping("/api/v1/geography/governorates")
public class GovernorateController
{
    private final GovernorateQueryService governorateQueryService;

    public GovernorateController(
            GovernorateQueryService governorateQueryService
    )
    {
        this.governorateQueryService = governorateQueryService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<GovernorateSummaryResponse>>
    listPalestinianGovernorates()
    {
        List<GovernorateSummaryResponse> governorates =
                governorateQueryService.listGovernorates();

        return ResponseEntity.ok(governorates);
    }
}