package ps.qaryati.api.administration.villagesuggestion.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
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
import org.springframework.web.servlet.mvc.method.annotation.MvcUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionReviewedResponse;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionSearchRequest;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionsResponse;
import ps.qaryati.api.administration.villagesuggestion.api.dto.ReviewNewVillageSuggestionRequest;
import ps.qaryati.api.administration.villagesuggestion.application.NewVillageSuggestionQueryService;
import ps.qaryati.api.administration.villagesuggestion.application.NewVillageSuggestionReviewService;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Lists visitor suggestions awaiting an administrator's decision and handles rejection or editor assignment. */
@RestController
@RequestMapping(value = "/api/v1/admin/new-village-suggestions", produces = MediaType.APPLICATION_JSON_VALUE)
public class NewVillageSuggestionController
{
    private static final String PATH = MvcUriComponentsBuilder
            .fromController(UriComponentsBuilder.newInstance(), NewVillageSuggestionController.class)
            .build().toUriString();
    private static final String REVIEW_PATH = "/{suggestionId}/review";

    private final NewVillageSuggestionQueryService suggestions;
    private final NewVillageSuggestionReviewService reviews;

    /**
     * Creates a new village suggestion controller with its required collaborators or values.
     *
     * @param suggestions the new village suggestion query service used by this component
     * @param reviews the new village suggestion review service used by this component
     */
    public NewVillageSuggestionController(NewVillageSuggestionQueryService suggestions,
                                          NewVillageSuggestionReviewService reviews)
    {
        this.suggestions = suggestions;
        this.reviews = reviews;
    }

    /**
     * Lists new-village suggestions matching the administrator’s filters.
     *
     * @param request the request values validated before applying the operation
     * @return the HTTP response with its status, headers, and response body
     */
    @GetMapping
    public ResponseEntity<NewVillageSuggestionsResponse> list(@Valid @ModelAttribute NewVillageSuggestionSearchRequest request)
    {
        Page<NewVillageSuggestionsResponse.Item> page = suggestions.list(request, this::reviewLink);
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("self", pageLink(request, page.getNumber()));
        if (page.hasPrevious())
        {
            links.put("prev", pageLink(request, page.getNumber() - 1));
        }
        if (page.hasNext())
        {
            links.put("next", pageLink(request, page.getNumber() + 1));
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new NewVillageSuggestionsResponse(
                        page.getContent(), page.getNumber(), page.getSize(),
                        page.getTotalElements(), page.getTotalPages(), links
                ));
    }

    /**
     * Rejects a suggestion or assigns it to an eligible editor and returns the recorded decision.
     *
     * @param suggestionId the visitor suggestion ID
     * @param request the request values validated before applying the operation
     * @param jwt the authenticated staff token
     * @param servletRequest the HTTP request carrying the correlation identifier
     * @return the HTTP response with its status, headers, and response body
     */
    @PatchMapping(value = REVIEW_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NewVillageSuggestionReviewedResponse> review(
            @PathVariable UUID suggestionId,
            @Valid @RequestBody ReviewNewVillageSuggestionRequest request,
            @AuthenticationPrincipal Jwt jwt,
            HttpServletRequest servletRequest
    )
    {
        NewVillageSuggestionReviewedResponse response = reviews.review(UUID.fromString(jwt.getSubject()), suggestionId,
                request, CorrelationIdFilter.getCorrelationId(servletRequest), PATH);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(response);
    }

    /**
     * Builds the review link used by the new village suggestion response.
     *
     * @param suggestionId the visitor suggestion ID
     * @return the applicable relative navigation link or links
     */
    private ApiLink reviewLink(UUID suggestionId)
    {
        String href = UriComponentsBuilder.fromPath(PATH).path(REVIEW_PATH).buildAndExpand(suggestionId).toUriString();
        return new ApiLink(href, "PATCH");
    }

    /**
     * Builds the page link used by the new village suggestion response.
     *
     * @param request the request values validated before applying the operation
     * @param page the zero-based page index
     * @return the applicable relative navigation link or links
     */
    private ApiLink pageLink(NewVillageSuggestionSearchRequest request, int page)
    {
        String href = UriComponentsBuilder.fromPath(PATH)
                .queryParam("status", request.status())
                .queryParam("page", page)
                .queryParam("size", request.size())
                .build().toUriString();
        return new ApiLink(href, "GET");
    }
}
