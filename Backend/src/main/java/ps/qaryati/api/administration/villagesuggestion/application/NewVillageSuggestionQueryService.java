package ps.qaryati.api.administration.villagesuggestion.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionSearchRequest;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionsResponse;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;

@Service
public class NewVillageSuggestionQueryService
{
    private final VisitorSuggestionRepository suggestions;

    public NewVillageSuggestionQueryService(VisitorSuggestionRepository suggestions)
    {
        this.suggestions = suggestions;
    }

    @Transactional(readOnly = true)
    public Page<NewVillageSuggestionsResponse.Item> list(NewVillageSuggestionSearchRequest request)
    {
        PageRequest page = PageRequest.of(request.page(), request.size(), Sort.by(Sort.Direction.DESC, "submittedAt", "id"));
        return suggestions.findByTypeAndStatus(SuggestionType.NEW_VILLAGE, request.status(), page).map(this::toItem);
    }

    private NewVillageSuggestionsResponse.Item toItem(VisitorSuggestion suggestion)
    {
        return new NewVillageSuggestionsResponse.Item(
                suggestion.getId(), suggestion.getStatus(), suggestion.getGovernorateId(),
                suggestion.getSuggestedArabicName(), suggestion.getSuggestedEnglishName(),
                suggestion.getSourceType(), suggestion.getSourceValue(), suggestion.getSourceTitle(),
                suggestion.getLocationDescription(), suggestion.getLatitude(), suggestion.getLongitude(),
                suggestion.getExplanation(), suggestion.getSubmittedAt(), suggestion.getReviewedAt(),
                suggestion.getRejectionReason()
        );
    }
}
