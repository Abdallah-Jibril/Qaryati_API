package ps.qaryati.api.contribution.visitorsuggestion.application;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ps.qaryati.api.contribution.visitorsuggestion.api.dto.NewVillageSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionAuditRepository;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.geography.governorate.infrastructure.GovernorateRepository;

import java.util.UUID;

@Service
public class VisitorSuggestionCommandService {

    private final VisitorSuggestionRepository suggestionRepository;
    private final GovernorateRepository governorateRepository;
    private final VisitorSuggestionAuditRepository auditRepository;

    public VisitorSuggestionCommandService(
            VisitorSuggestionRepository suggestionRepository,
            GovernorateRepository governorateRepository,
            VisitorSuggestionAuditRepository auditRepository
    ) {
        this.suggestionRepository = suggestionRepository;
        this.governorateRepository = governorateRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public UUID submitNewVillage(
            NewVillageSuggestionRequest request,
            String correlationId
    ) {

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

        VisitorSuggestion savedSuggestion =
                suggestionRepository.saveAndFlush(suggestion);

        UUID suggestionId = savedSuggestion.getId();

        auditRepository.recordSubmission(suggestionId, correlationId);

        return suggestionId;
    }
}