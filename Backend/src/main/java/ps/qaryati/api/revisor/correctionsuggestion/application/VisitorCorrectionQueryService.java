package ps.qaryati.api.revisor.correctionsuggestion.application;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.revisor.correctionsuggestion.api.VisitorCorrectionController;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionPageResponse.Item;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionSearchRequest;
import ps.qaryati.api.shared.domain.BaseEntity;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.visitor.contribution.domain.SuggestionType;
import ps.qaryati.api.visitor.contribution.domain.VisitorSuggestion;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.visitor.geography.village.api.VillageNavigation;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Compares the visitor's proposed correction with the currently stored village value. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class VisitorCorrectionQueryService
{
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "submittedAt", "id");

    private final VisitorSuggestionRepository suggestions;
    private final VillageRepository villages;
    private final ObjectMapper json;

    /**
     * Loads one page of visitor corrections and the catalog records that they reference.
     *
     * @param search the status and page bounds
     * @return the suggestions and their current values, in newest-first order
     */
    public Page<Item> list(VisitorCorrectionSearchRequest search)
    {
        var page = suggestions.findByTypeAndStatus(SuggestionType.CORRECTION, search.status(),
                PageRequest.of(search.page(), search.size(), NEWEST_FIRST));
        var villageIds = page.stream().map(VisitorSuggestion::getVillageId).distinct().toList();
        var catalog = villages.findAllByIdIn(villageIds).stream()
                .collect(Collectors.toMap(BaseEntity::getId, Function.identity()));
        return page.map(suggestion -> toItem(suggestion, catalog.get(suggestion.getVillageId())));
    }

    /**
     * Maps a correction to its proposed and current values with the applicable public link.
     *
     * @param suggestion the stored visitor proposal
     * @param village the village referenced by the suggestion
     * @return the comparison used by the review queue
     */
    private Item toItem(VisitorSuggestion suggestion, Village village)
    {
        JsonNode recordValues = json.valueToTree(village);
        var currentValue = recordValues.path(suggestion.getFieldName()).asString(null);
        Map<String, ApiLink> links = new LinkedHashMap<>();
        if (Village.AdministrativeStatus.PUBLISHED.name().equals(village.getStatus()))
            links.put("village", VillageNavigation.details(village.getId()));
        if (suggestion.getStatus() == SuggestionStatus.SUBMITTED)
            links.put("review", VisitorCorrectionController.reviewLink(suggestion.getId()));
        return new Item(suggestion.getId(), suggestion.getStatus(), village.getId(), village.getArabicName(),
                village.getEnglishName(), village.getStatus(), suggestion.getFieldName(), currentValue,
                suggestion.getProposedValue(), suggestion.getSourceType(), suggestion.getSourceValue(),
                suggestion.getSourceTitle(), suggestion.getExplanation(), suggestion.getSubmittedAt(),
                suggestion.getReviewedAt(), suggestion.getRejectionReason(), Map.copyOf(links));
    }
}
