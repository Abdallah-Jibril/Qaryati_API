package ps.qaryati.api.administration.villagesuggestion.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.villagesuggestion.api.dto.NewVillageSuggestionReviewedResponse;
import ps.qaryati.api.administration.villagesuggestion.api.dto.ReviewNewVillageSuggestionRequest;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionStatus;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionType;
import ps.qaryati.api.contribution.visitorsuggestion.domain.VisitorSuggestion;
import ps.qaryati.api.contribution.visitorsuggestion.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.editorial.contentrequest.domain.VillageContentRequest;
import ps.qaryati.api.editorial.contentrequest.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.geography.governorate.infrastructure.GovernorateRepository;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static ps.qaryati.api.administration.villagesuggestion.application.NewVillageSuggestionReviewException.Failure.*;

@Service
@RequiredArgsConstructor
public class NewVillageSuggestionReviewService
{
    private static final String STATUS = "status";

    private final VisitorSuggestionRepository suggestions;
    private final StaffUserRepository staffUsers;
    private final GovernorateRepository governorates;
    private final VillageRepository villages;
    private final VillageContentRequestRepository drafts;
    private final AuditLogWriter audit;

    @Transactional
    public NewVillageSuggestionReviewedResponse review(UUID adminId, UUID suggestionId,
                                                      ReviewNewVillageSuggestionRequest request, String correlationId,
                                                      String suggestionsPath)
    {
        VisitorSuggestion suggestion = suggestions.findLockedByIdAndType(suggestionId, SuggestionType.NEW_VILLAGE)
                .orElseThrow(() -> new NewVillageSuggestionReviewException(SUGGESTION_NOT_FOUND));
        if (suggestion.getStatus() != SuggestionStatus.SUBMITTED)
        {
            throw new NewVillageSuggestionReviewException(ALREADY_REVIEWED);
        }

        if (request.decision() == ReviewNewVillageSuggestionRequest.Decision.REJECT)
        {
            suggestion.reject(request.note(), Instant.now());
            writeAudit(new AuditContext(adminId, StaffRole.ADMIN, null, null, null, correlationId),
                    suggestion, "SUGGESTION_REJECTED", Map.of(STATUS, suggestion.getStatus(), "rejectionReason", request.note()));

            return new NewVillageSuggestionReviewedResponse(suggestionId, request.decision(), suggestion.getStatus(),
                    suggestion.getReviewedAt(), suggestion.getRejectionReason(), null, null, null,
                    links(suggestionsPath, suggestion.getStatus()));
        }

        StaffUser editor = staffUsers.findLockedById(request.editorId())
                .orElseThrow(() -> new NewVillageSuggestionReviewException(EDITOR_NOT_FOUND));
        if (editor.getRole() != StaffRole.EDITOR || !editor.isActive() || editor.isLocked())
        {
            throw new NewVillageSuggestionReviewException(EDITOR_UNAVAILABLE);
        }

        Village village = createDraftVillage(suggestion);
        VillageContentRequest draft = drafts.saveAndFlush(VillageContentRequest.assignedNewVillage(
                village.getId(), suggestionId, adminId, editor.getId(), suggestion.getSuggestedEnglishName()));
        suggestion.accept(Instant.now());

        Map<String, Object> after = new LinkedHashMap<>();
        after.put(STATUS, suggestion.getStatus());
        after.put("assignedEditorId", editor.getId());
        after.put("draftRequestId", draft.getId());
        if (request.note() != null)
        {
            after.put("note", request.note());
        }
        writeAudit(new AuditContext(adminId, StaffRole.ADMIN, editor.getId(), village.getId(), draft.getId(), correlationId),
                suggestion, "SUGGESTION_ACCEPTED", after);

        return new NewVillageSuggestionReviewedResponse(suggestionId, request.decision(), suggestion.getStatus(),
                suggestion.getReviewedAt(), null, editor.getId(), draft.getId(), village.getId(),
                links(suggestionsPath, suggestion.getStatus()));
    }

    private Village createDraftVillage(VisitorSuggestion suggestion)
    {
        String arabicName = suggestion.getSuggestedArabicName();
        String englishName = suggestion.getSuggestedEnglishName();
        if (arabicName.codePointCount(0, arabicName.length()) > Village.NAME_MAX_LENGTH
                || englishName.codePointCount(0, englishName.length()) > Village.NAME_MAX_LENGTH)
        {
            throw new NewVillageSuggestionReviewException(VILLAGE_NAME_TOO_LONG);
        }

        // Serialize duplicate checks and draft creation within the same governorate.
        UUID governorateId = governorates.findLockedById(suggestion.getGovernorateId()).orElseThrow().getId();
        if (villages.existsByGovernorateIdAndArabicNameIgnoreCase(governorateId, arabicName)
                || villages.existsByGovernorateIdAndEnglishNameIgnoreCase(governorateId, englishName))
        {
            throw new NewVillageSuggestionReviewException(DUPLICATE_VILLAGE);
        }

        return villages.save(Village.draft(governorateId, arabicName, englishName,
                suggestion.getLatitude(), suggestion.getLongitude(), suggestion.getLocationDescription()));
    }

    private void writeAudit(AuditContext context, VisitorSuggestion suggestion, String action, Map<String, ?> after)
    {
        audit.write(context, new AuditEvent(action, "VISITOR_SUGGESTION", suggestion.getId(), action),
                Map.of(STATUS, SuggestionStatus.SUBMITTED), after);
    }

    private Map<String, ApiLink> links(String suggestionsPath, SuggestionStatus status)
    {
        return Map.of(
                "suggestions", new ApiLink(suggestionsPath, "GET"),
                "reviewedSuggestions", new ApiLink(suggestionsPath + "?status=" + status.name(), "GET")
        );
    }
}
