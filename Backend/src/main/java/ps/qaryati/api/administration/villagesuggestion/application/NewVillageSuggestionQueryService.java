package ps.qaryati.api.administration.villagesuggestion.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionSearchRequest;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionsResponse;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/** Reads new village suggestion records within the caller’s applicable scope. */
@Service
public class NewVillageSuggestionQueryService
{
    private final VisitorSuggestionRepository suggestions;

    /**
     * Creates a new village suggestion query service with its required collaborators or values.
     *
     * @param suggestions the visitor suggestion repository used by this component
     */
    public NewVillageSuggestionQueryService(VisitorSuggestionRepository suggestions)
    {
        this.suggestions = suggestions;
    }

    /**
     * Lists matching new village suggestion records for the request.
     *
     * @param request the request values validated before applying the operation
     * @param reviewLink the review link supplied to this operation
     * @return the requested page and its pagination totals
     */
    @Transactional(readOnly = true)
    public Page<NewVillageSuggestionsResponse.Item> list(NewVillageSuggestionSearchRequest request,
                                                        Function<UUID, ApiLink> reviewLink)
    {
        PageRequest page = PageRequest.of(request.page(), request.size(), Sort.by(Sort.Direction.DESC, "submittedAt", "id"));
        return suggestions.findByTypeAndStatus(SuggestionType.NEW_VILLAGE, request.status(), page)
                .map(suggestion -> toItem(suggestion, reviewLink));
    }

    /**
     * Maps the supplied new village suggestion data to item form.
     *
     * @param suggestion the suggestion supplied to this operation
     * @param reviewLink the review link supplied to this operation
     * @return the resulting item
     */
    private NewVillageSuggestionsResponse.Item toItem(VisitorSuggestion suggestion, Function<UUID, ApiLink> reviewLink)
    {
        Map<String, ApiLink> links = suggestion.getStatus() == SuggestionStatus.SUBMITTED
                ? Map.of("review", reviewLink.apply(suggestion.getId()))
                : Map.of();
        return new NewVillageSuggestionsResponse.Item(
                suggestion.getId(), suggestion.getStatus(), suggestion.getGovernorateId(),
                suggestion.getSuggestedArabicName(), suggestion.getSuggestedEnglishName(),
                suggestion.getSourceType(), suggestion.getSourceValue(), suggestion.getSourceTitle(),
                suggestion.getLocationDescription(), suggestion.getLatitude(), suggestion.getLongitude(),
                suggestion.getExplanation(), suggestion.getSubmittedAt(), suggestion.getReviewedAt(),
                suggestion.getRejectionReason(), links
        );
    }
}
