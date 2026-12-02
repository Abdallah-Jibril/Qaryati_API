
package ps.qaryati.api.visitor.contribution.application;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.visitor.contribution.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.visitor.contribution.api.dto.VillageCorrectionSuggestionRequest;
import ps.qaryati.api.visitor.contribution.domain.VisitorSuggestion;
import ps.qaryati.api.visitor.contribution.domain.WikidataEvidence;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionAuditRepository;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.visitor.geography.governorate.infrastructure.GovernorateRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.util.UUID;

/** Validates and applies visitor suggestion changes in the application transaction. */
@Service
public class VisitorSuggestionCommandService {

    private final VisitorSuggestionRepository suggestionRepository;
    private final GovernorateRepository governorateRepository;
    private final VillageRepository villageRepository;
    private final VisitorSuggestionAuditRepository auditRepository;

    /**
     * Creates a visitor suggestion command service with its required collaborators or values.
     *
     * @param suggestionRepository the visitor suggestion repository used by this component
     * @param governorateRepository the governorate repository used by this component
     * @param villageRepository the village repository used by this component
     * @param auditRepository the visitor suggestion audit repository used by this component
     */
    public VisitorSuggestionCommandService(
            VisitorSuggestionRepository suggestionRepository,
            GovernorateRepository governorateRepository,
            VillageRepository villageRepository,
            VisitorSuggestionAuditRepository auditRepository
    ) {
        this.suggestionRepository = suggestionRepository;
        this.governorateRepository = governorateRepository;
        this.villageRepository = villageRepository;
        this.auditRepository = auditRepository;
    }

    /**
     * Submit a suggestion for a new village.
     * The existing village creation workflow remains unchanged.
     */
    @Transactional
    public UUID submitNewVillage(
            NewVillageSuggestionRequest request,
            String correlationId
    ) {
        return persistNewVillage(request, correlationId, null);
    }

    /** Saves the suggestion and its optional provider evidence with a submission audit event. */
    @Transactional
    public UUID submitNewVillage(NewVillageSuggestionRequest request, String correlationId, WikidataEvidence evidence) {
        return persistNewVillage(request, correlationId, evidence);
    }

    /** Checks the governorate and persists the original visitor values beside the external evidence. */
    private UUID persistNewVillage(NewVillageSuggestionRequest request, String correlationId, WikidataEvidence evidence) {
        if (!governorateRepository.existsById(request.governorateId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Governorate not found"
            );
        }

        VisitorSuggestion suggestion = VisitorSuggestion.createNewVillage(
                request.governorateId(),
                request.suggestedArabicName(),
                request.suggestedEnglishName(),
                request.sourceType(),
                request.sourceValue(),
                request.sourceTitle(),
                request.locationDescription(),
                request.latitude(),
                request.longitude(),
                request.explanation()
        );
        suggestion.recordNewVillageDetails(request.details() == null ? null : request.details().toProposal(), evidence);

        VisitorSuggestion savedSuggestion =
                suggestionRepository.saveAndFlush(suggestion);

        UUID suggestionId = savedSuggestion.getId();

        auditRepository.recordSubmission(suggestionId, correlationId);

        return suggestionId;
    }

    /**
     * Submit a correction suggestion for an existing published village.
     * The original village data is not modified.
     */
    @Transactional
    public UUID submitCorrection(
            VillageCorrectionSuggestionRequest request,
            String correlationId
    ) {

        // Verify that the village exists and is published.
        if (villageRepository.findByIdAndStatus(
                request.villageId(),
                "PUBLISHED"
        ).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Published village not found"
            );
        }

        // Create a correction suggestion.
        VisitorSuggestion suggestion = VisitorSuggestion.createCorrection(
                request.villageId(),
                request.fieldName(),
                request.proposedValue(),
                request.sourceType(),
                request.sourceValue(),
                request.sourceTitle(),
                request.explanation()
        );

        // Save the suggestion.
        VisitorSuggestion savedSuggestion =
                suggestionRepository.saveAndFlush(suggestion);

        UUID suggestionId = savedSuggestion.getId();

        // Record the submission in the audit log.
        auditRepository.recordSubmission(suggestionId, correlationId);

        return suggestionId;
    }
}
