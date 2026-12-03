package ps.qaryati.api.revisor.correctionsuggestion.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.ReviewVisitorCorrectionRequest;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionPageResponse;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionReviewedResponse;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionSearchRequest;
import ps.qaryati.api.revisor.correctionsuggestion.application.VisitorCorrectionDecisionService;
import ps.qaryati.api.revisor.correctionsuggestion.application.VisitorCorrectionQueryService;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

/** Lists visitor corrections and records their decisions for authenticated revisors. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/revisor/visitor-correction-suggestions", produces = MediaType.APPLICATION_JSON_VALUE)
public class VisitorCorrectionController
{
    private static final String REVIEW_SEGMENT = "review";

    private final VisitorCorrectionQueryService corrections;
    private final VisitorCorrectionDecisionService decisions;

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

    /**
     * Records the approved or rejected decision on a submitted correction.
     *
     * @param jwt the authenticated Revisor token
     * @param suggestionId the visitor correction ID
     * @param input the decision, reviewed baseline, and note
     * @param request the request supplying the correlation ID
     * @return the saved outcome and navigation links
     */
    @PatchMapping(value = "/{suggestionId}/" + REVIEW_SEGMENT, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<VisitorCorrectionReviewedResponse> review(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID suggestionId, @Valid @RequestBody ReviewVisitorCorrectionRequest input,
            HttpServletRequest request)
    {
        var result = decisions.review(UUID.fromString(jwt.getSubject()), suggestionId, input,
                CorrelationIdFilter.getCorrelationId(request));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }

    /**
     * Builds the review action for a correction that is still open.
     *
     * @param suggestionId the submitted correction ID
     * @return the review action for this suggestion
     */
    public static ApiLink reviewLink(UUID suggestionId)
    {
        return new ApiLink(ApiNavigation.route(VisitorCorrectionController.class)
                .pathSegment(suggestionId.toString(), REVIEW_SEGMENT).build().toUriString(), "PATCH");
    }
}
