package ps.qaryati.api.reference.citationassessment.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import ps.qaryati.api.reference.citationassessment.api.dto.*;
import ps.qaryati.api.reference.citationassessment.application.*;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import java.util.UUID;

/** Lets assigned revisors inspect source citations and record a decision while the review is active. */
@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/revisor/source-citations", produces = MediaType.APPLICATION_JSON_VALUE)
public class CitationAssessmentController
{
    public static final String ASSESSMENT_SEGMENT = "assessment";
    private final CitationAssessmentQueryService queries;
    private final CitationAssessmentCommandService commands;

    /**
     * Lists citations in the authenticated revisor’s active reviews and preserves the selected status in page links.
     *
     * @param jwt the authenticated staff token
     * @param search the filters and pagination selected by the caller
     * @return the resulting citation assessment page response
     */
    @GetMapping
    public CitationAssessmentPageResponse list(@AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute CitationAssessmentSearchRequest search)
    {
        var page = queries.list(identity(jwt), search);
        return page.withLinks(ApiNavigation.pages(page.page(), page.totalPages(), CitationAssessmentSearchRequest.MAX_PAGE,
                target -> ApiNavigation.get(ApiNavigation.route(CitationAssessmentController.class)
                        .queryParam("status", search.status()).queryParam("page", target).queryParam("size", page.size()))));
    }

    /**
     * Returns an assigned citation, its source, and the proposed change it supports.
     *
     * @param jwt the authenticated staff token
     * @param citationId the source citation ID
     * @return the resulting citation assessment detail response
     */
    @GetMapping("/{citationId}")
    public CitationAssessmentDetailResponse get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID citationId)
    {
        return queries.get(identity(jwt), citationId);
    }

    /**
     * Records an accepted or rejected evidence decision for the assigned citation.
     *
     * @param jwt the authenticated staff token
     * @param citationId the source citation ID
     * @param body the submitted request body
     * @param request the request values validated before applying the operation
     * @return the resulting citation assessment detail response
     */
    @PutMapping(value = "/{citationId}/" + ASSESSMENT_SEGMENT, consumes = MediaType.APPLICATION_JSON_VALUE)
    public CitationAssessmentDetailResponse assess(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID citationId, @Valid @RequestBody AssessCitationRequest body,
            HttpServletRequest request)
    {
        return commands.assess(identity(jwt), citationId, body,
                CorrelationIdFilter.getCorrelationId(request));
    }

    /**
     * Reads the revisor account ID from the authenticated JWT subject.
     *
     * @param jwt the authenticated staff token
     * @return the identifier of the selected or created record
     */
    private static UUID identity(Jwt jwt)
    {
        try
        {
            if (jwt == null || jwt.getSubject() == null) throw new IllegalArgumentException();
            return UUID.fromString(jwt.getSubject());
        }
        catch (IllegalArgumentException _)
        {
            throw new CitationAssessmentAuthorizationException();
        }
    }
}
