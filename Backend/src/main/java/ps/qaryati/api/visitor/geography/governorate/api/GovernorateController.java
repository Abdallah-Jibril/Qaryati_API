package ps.qaryati.api.visitor.geography.governorate.api;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.application.GovernorateQueryService;

import java.util.List;

/** Lists governorates and provides links to their published villages. */
@RestController
@RequestMapping("/api/v1/geography/governorates")
public class GovernorateController
{
    private final GovernorateQueryService governorateQueryService;

    /**
     * Creates a governorate controller with its required collaborators or values.
     *
     * @param governorateQueryService the governorate query service used by this component
     */
    public GovernorateController(
            GovernorateQueryService governorateQueryService
    )
    {
        this.governorateQueryService = governorateQueryService;
    }

    /**
     * Lists governorates ordered by English name for the public catalog.
     *
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<GovernorateSummaryResponse>>
    listPalestinianGovernorates()
    {
        List<GovernorateSummaryResponse> governorates =
                governorateQueryService.listGovernorates();

        return ResponseEntity.ok(governorates);
    }
}
