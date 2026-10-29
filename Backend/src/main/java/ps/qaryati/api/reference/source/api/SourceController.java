package ps.qaryati.api.reference.source.api;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.application.SourceQueryService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(
        value = "/api/v1/reference/sources",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class SourceController
{
    private final SourceQueryService sourceQueryService;

    public SourceController(SourceQueryService sourceQueryService)
    {
        this.sourceQueryService = sourceQueryService;
    }

    @GetMapping
    public ResponseEntity<List<SourceSummaryResponse>> listSources()
    {
        return ResponseEntity.ok(sourceQueryService.listSources());
    }

    @GetMapping("/{id}")
    public ResponseEntity<SourceDetailResponse> getSource(
            @PathVariable UUID id
    )
    {
        return ResponseEntity.ok(sourceQueryService.getSource(id));
    }
}
