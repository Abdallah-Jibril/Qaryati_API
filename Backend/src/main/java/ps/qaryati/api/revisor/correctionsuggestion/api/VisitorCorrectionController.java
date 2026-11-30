package ps.qaryati.api.revisor.correctionsuggestion.api;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionPageResponse;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionSearchRequest;
import ps.qaryati.api.revisor.correctionsuggestion.application.VisitorCorrectionQueryService;
import ps.qaryati.api.shared.web.ApiNavigation;

/** Lists visitor-submitted corrections for authenticated revisors. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/revisor/visitor-correction-suggestions", produces = MediaType.APPLICATION_JSON_VALUE)
public class VisitorCorrectionController
{
    private final VisitorCorrectionQueryService corrections;

    /**
     * Returns the visitor correction queue, defaulting to the most recent submitted items.
     *
     * @param search the validated status and pagination filters
     * @return a page with the stored proposals, current values, and links
     */
    @GetMapping
    public ResponseEntity<VisitorCorrectionPageResponse> list(@Valid @ModelAttribute VisitorCorrectionSearchRequest search)
    {
        var page = corrections.list(search);
        var links = ApiNavigation.pages(page.getNumber(), page.getTotalPages(), VisitorCorrectionSearchRequest.MAX_PAGE,
                index -> ApiNavigation.get(ApiNavigation.route(VisitorCorrectionController.class)
                        .queryParam("status", search.status()).queryParam("page", index).queryParam("size", search.size())));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new VisitorCorrectionPageResponse(page.getContent(), page.getNumber(), page.getSize(),
                        page.getTotalElements(), page.getTotalPages(), links));
    }
}
