package ps.qaryati.api.reference.source.api;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.reference.source.api.dto.CreateSourceRequest;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.api.dto.UpdateSourceRequest;
import ps.qaryati.api.reference.source.application.SourceCommandService;
import ps.qaryati.api.reference.source.application.SourceQueryService;

import java.net.URI;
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
    private final SourceCommandService sourceCommandService;

    public SourceController(
            SourceQueryService sourceQueryService,
            SourceCommandService sourceCommandService
    )
    {
        this.sourceQueryService = sourceQueryService;
        this.sourceCommandService = sourceCommandService;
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

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SourceDetailResponse> createSource(
            @Valid @RequestBody CreateSourceRequest request
    )
    {
        SourceDetailResponse source = sourceCommandService.createSource(request);
        URI location = URI.create("/api/v1/reference/sources/" + source.id());

        return ResponseEntity.created(location).body(source);
    }

    @PutMapping(
            value = "/{id}",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SourceDetailResponse> updateSource(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateSourceRequest request
    )
    {
        return ResponseEntity.ok(sourceCommandService.updateSource(id, request));
    }
}
