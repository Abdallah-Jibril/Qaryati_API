package ps.qaryati.api.reference.source.api;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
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
import ps.qaryati.api.shared.web.ApiNavigation;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Maintains the shared source catalog for authenticated staff. Draft citations reference individual source records. */
@RestController
@RequestMapping(
        value = "/api/v1/reference/sources",
        produces = MediaType.APPLICATION_JSON_VALUE
)
public class SourceController
{
    private final SourceQueryService sourceQueryService;
    private final SourceCommandService sourceCommandService;

    /**
     * Creates a source controller with its required collaborators or values.
     *
     * @param sourceQueryService the source query service used by this component
     * @param sourceCommandService the source command service used by this component
     */
    public SourceController(
            SourceQueryService sourceQueryService,
            SourceCommandService sourceCommandService
    )
    {
        this.sourceQueryService = sourceQueryService;
        this.sourceCommandService = sourceCommandService;
    }

    /**
     * Returns the authenticated staff source collection with links to each record.
     *
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping
    public ResponseEntity<List<SourceSummaryResponse>> listSources()
    {
        var self = ApiNavigation.get(ApiNavigation.route(SourceController.class));
        return ResponseEntity.ok().header(HttpHeaders.LINK, ApiNavigation.header(self, "self"))
                .body(sourceQueryService.listSources());
    }

    /**
     * Returns the requested source and navigation to the catalog.
     *
     * @param id the identifier of the requested record
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping("/{id}")
    public ResponseEntity<SourceDetailResponse> getSource(
            @PathVariable UUID id
    )
    {
        return ResponseEntity.ok(sourceQueryService.getSource(id));
    }

    /**
     * Creates a source and sets Location to the new record’s detail URI.
     *
     * @param request the request values validated before applying the operation
     * @return the HTTP response with its status, headers, and response body
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SourceDetailResponse> createSource(
            @Valid @RequestBody CreateSourceRequest request
    )
    {
        SourceDetailResponse source = sourceCommandService.createSource(request);
        URI location = URI.create(ApiNavigation.item(SourceController.class, source.id()).href());

        return ResponseEntity.created(location).body(source);
    }

    /**
     * Updates the identified source and returns its current details.
     *
     * @param id the identifier of the requested record
     * @param request the request values validated before applying the operation
     * @return the HTTP response with its status, headers, and response body
     */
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
