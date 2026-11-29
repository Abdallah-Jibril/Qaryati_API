package ps.qaryati.api.editorial.contentrequest.api;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ps.qaryati.api.editorial.contentrequest.api.dto.EligibleRevisorResponse;
import ps.qaryati.api.editorial.contentrequest.application.EligibleRevisorQueryService;
import ps.qaryati.api.shared.web.ApiLink;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/editor/revisors", produces = MediaType.APPLICATION_JSON_VALUE)
public class EligibleRevisorController
{
    private final EligibleRevisorQueryService revisors;

    @GetMapping
    public ResponseEntity<EligibleRevisorsResponse> list()
    {
        String path = ServletUriComponentsBuilder.fromCurrentContextPath().path("/api/v1/editor/revisors")
                .build().getPath();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new EligibleRevisorsResponse(revisors.list(), Map.of("self", new ApiLink(path, "GET"))));
    }

    public record EligibleRevisorsResponse(List<EligibleRevisorResponse> content,
                                           @com.fasterxml.jackson.annotation.JsonProperty("_links")
                                           Map<String, ApiLink> links) {}
}
