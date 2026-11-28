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
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/revisor/source-citations", produces = MediaType.APPLICATION_JSON_VALUE)
public class CitationAssessmentController
{
    private final CitationAssessmentQueryService queries;
    private final CitationAssessmentCommandService commands;

    @GetMapping
    public CitationAssessmentPageResponse list(@AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute CitationAssessmentSearchRequest search)
    {
        return queries.list(identity(jwt), search);
    }

    @GetMapping("/{citationId}")
    public CitationAssessmentDetailResponse get(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID citationId)
    {
        return queries.get(identity(jwt), citationId);
    }

    @PutMapping(value = "/{citationId}/assessment", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CitationAssessmentDetailResponse assess(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID citationId, @Valid @RequestBody AssessCitationRequest body,
            HttpServletRequest request)
    {
        return commands.assess(identity(jwt), citationId, body,
                CorrelationIdFilter.getCorrelationId(request));
    }

    private static UUID identity(Jwt jwt)
    {
        try
        {
            if (jwt == null || jwt.getSubject() == null) throw new IllegalArgumentException();
            return UUID.fromString(jwt.getSubject());
        }
        catch (IllegalArgumentException exception)
        {
            throw new CitationAssessmentAuthorizationException();
        }
    }
}
