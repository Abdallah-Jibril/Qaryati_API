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

@Service
public class NewVillageSuggestionQueryService
{
    private final VisitorSuggestionRepository suggestions;

    public NewVillageSuggestionQueryService(VisitorSuggestionRepository suggestions)
    {
        this.suggestions = suggestions;
    }

    @Transactional(readOnly = true)
    public Page<NewVillageSuggestionsResponse.Item> list(NewVillageSuggestionSearchRequest request,
                                                        Function<UUID, ApiLink> reviewLink)
    {
        PageRequest page = PageRequest.of(request.page(), request.size(), Sort.by(Sort.Direction.DESC, "submittedAt", "id"));
        return suggestions.findByTypeAndStatus(SuggestionType.NEW_VILLAGE, request.status(), page)
                .map(suggestion -> toItem(suggestion, reviewLink));
    }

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
