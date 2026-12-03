package ps.qaryati.api.editor.villagedraft.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ps.qaryati.api.editor.villagedraft.api.dto.EligibleRevisorResponse;
import ps.qaryati.api.editor.villagedraft.application.EligibleRevisorQueryService;
import ps.qaryati.api.shared.web.ApiLink;
import java.util.List;
import java.util.Map;

/** Exposes the revisor choices available when an editor submits a draft. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/editor/revisors", produces = MediaType.APPLICATION_JSON_VALUE)
public class EligibleRevisorController
{
    private final EligibleRevisorQueryService revisors;

    /** Returns active, unlocked revisors with a link to the collection. */
    @GetMapping
    public ResponseEntity<EligibleRevisorsResponse> list()
    {
        String path = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/v1/editor/revisors")
                .build().getPath();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new EligibleRevisorsResponse(revisors.list(), Map.of("self", new ApiLink(path, "GET"))));
    }

    /** Contains the selectable reviewers and collection navigation. */
    public record EligibleRevisorsResponse(List<EligibleRevisorResponse> content,
                                           @com.fasterxml.jackson.annotation.JsonProperty("_links")
                                           Map<String, ApiLink> links) {}
}
