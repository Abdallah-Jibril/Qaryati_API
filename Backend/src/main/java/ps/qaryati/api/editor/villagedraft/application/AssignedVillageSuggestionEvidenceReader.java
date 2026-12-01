package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.villagedraft.api.dto.VillageSuggestionEvidenceResponse;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.visitor.contribution.domain.SuggestionType;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;

import java.util.Optional;
import java.util.UUID;

/** Called only after the assignment's owner and eligibility checks succeed. */
@Component
@RequiredArgsConstructor
public class AssignedVillageSuggestionEvidenceReader {
    private final VisitorSuggestionRepository suggestions;

    public Optional<VillageSuggestionEvidenceResponse> find(UUID suggestionId) {
        if (suggestionId == null) return Optional.empty();
        return suggestions.findById(suggestionId)
                .filter(s -> s.getType() == SuggestionType.NEW_VILLAGE && s.getStatus() == SuggestionStatus.ACCEPTED)
                .map(s -> new VillageSuggestionEvidenceResponse(s.getId(), s.getSuggestedArabicName(),
                        s.getSuggestedEnglishName(), s.getSourceType(), s.getSourceValue(), s.getSourceTitle(),
                        s.getLocationDescription(), s.getLatitude(), s.getLongitude(), s.getExplanation(),
                        s.getSubmittedAt(), s.getReviewedAt(), s.getVisitorDetails(), s.getWikidataEvidence()));
    }
}
