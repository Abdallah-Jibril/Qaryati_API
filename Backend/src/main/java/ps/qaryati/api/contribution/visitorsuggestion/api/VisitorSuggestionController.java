
package ps.qaryati.api.contribution.visitorsuggestion.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ps.qaryati.api.contribution.visitorsuggestion.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.api.dto.VillageCorrectionSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.api.dto.SuggestionSubmittedResponse;
import ps.qaryati.api.contribution.visitorsuggestion.application.VisitorSuggestionCommandService;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.geography.village.api.VillageController;
import ps.qaryati.api.geography.village.api.VillageNavigation;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.Map;
import java.util.UUID;

/** Accepts anonymous village proposals and corrections for later review. */
@RestController
@RequestMapping("/api/v1/contribution/visitor-suggestions")
public class VisitorSuggestionController {

    private final VisitorSuggestionCommandService suggestionService;

    /**
     * Creates a visitor suggestion controller with its required collaborators or values.
     *
     * @param suggestionService the visitor suggestion command service used by this component
     */
    public VisitorSuggestionController(
            VisitorSuggestionCommandService suggestionService
    ) {
        this.suggestionService = suggestionService;
    }

    /**
     * Submit a suggestion for a new village.
     */
    @PostMapping("/new-village")
    public ResponseEntity<SuggestionSubmittedResponse> submitNewVillage(
            @Valid @RequestBody NewVillageSuggestionRequest request,
            HttpServletRequest httpRequest
    ) {
        String correlationId =
                CorrelationIdFilter.getCorrelationId(httpRequest);

        UUID suggestionId =
                suggestionService.submitNewVillage(request, correlationId);

        SuggestionSubmittedResponse response =
                new SuggestionSubmittedResponse(
                        suggestionId,
                        SuggestionStatus.SUBMITTED,
                        Map.of("villages", ApiNavigation.get(ApiNavigation.route(VillageController.class)))
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * Submit a correction suggestion for a published village.
     * The original village is not modified.
     */
    @PostMapping("/correction")
    public ResponseEntity<SuggestionSubmittedResponse> submitCorrection(
            @Valid @RequestBody VillageCorrectionSuggestionRequest request,
            HttpServletRequest httpRequest
    ) {
        String correlationId =
                CorrelationIdFilter.getCorrelationId(httpRequest);

        UUID suggestionId =
                suggestionService.submitCorrection(request, correlationId);

        SuggestionSubmittedResponse response =
                new SuggestionSubmittedResponse(
                        suggestionId,
                        SuggestionStatus.SUBMITTED,
                        Map.of("village", VillageNavigation.details(request.villageId()))
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
