package ps.qaryati.api.revisor.correctionsuggestion.application;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.revisor.correctionsuggestion.api.VisitorCorrectionController;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.ReviewVisitorCorrectionRequest;
import ps.qaryati.api.revisor.correctionsuggestion.api.dto.VisitorCorrectionReviewedResponse;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleException;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewContentRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.visitor.contribution.domain.SuggestionStatus;
import ps.qaryati.api.visitor.contribution.domain.SuggestionType;
import ps.qaryati.api.visitor.contribution.domain.VisitorSuggestion;
import ps.qaryati.api.visitor.contribution.infrastructure.VisitorSuggestionRepository;
import ps.qaryati.api.visitor.geography.village.api.VillageNavigation;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static ps.qaryati.api.revisor.correctionsuggestion.application.VisitorCorrectionDecisionException.Failure.*;

/** Records one terminal decision and its audit event in the same transaction. */
@Service
@RequiredArgsConstructor
public class VisitorCorrectionDecisionService
{
    private static final String STATUS = "status";
    private static final String CURRENT_VALUE = "currentValue";

    private final VisitorSuggestionRepository suggestions;
    private final VillageRepository villages;
    private final ReviewContentRepository content;
    private final AuditLogWriter audit;
    private final ObjectMapper json;

    /**
     * Applies a supported correction or rejects it with a recorded reason.
     *
     * @param reviewer the authenticated Revisor
     * @param suggestionId the original correction suggestion
     * @param input the decision and the baseline seen by the Revisor
     * @param correlationId the identifier shared with the audit event
     * @return the saved decision and available links
     */
    @Transactional
    public VisitorCorrectionReviewedResponse review(UUID reviewer, UUID suggestionId,
                                                     ReviewVisitorCorrectionRequest input, String correlationId)
    {
        var suggestion = suggestions.findLockedByIdAndType(suggestionId, SuggestionType.CORRECTION)
                .orElseThrow(() -> new VisitorCorrectionDecisionException(NOT_FOUND));
        if (suggestion.getStatus() != SuggestionStatus.SUBMITTED)
            throw new VisitorCorrectionDecisionException(ALREADY_REVIEWED);

        var village = villages.findLockedById(suggestion.getVillageId())
                .orElseThrow(() -> new VisitorCorrectionDecisionException(VILLAGE_UNAVAILABLE));
        String field = suggestion.getFieldName();
        String before = currentValue(village, field);
        Instant now = Instant.now();
        String action;
        if (input.decision() == ReviewVisitorCorrectionRequest.Decision.APPROVE)
        {
            approve(suggestion, village, input.expectedCurrentValue(), before, now);
            suggestion.accept(now);
            action = "SUGGESTION_ACCEPTED";
        }
        else
        {
            suggestion.reject(input.note(), now);
            action = "SUGGESTION_REJECTED";
        }

        String after = currentValue(village, field);
        audit.write(new AuditContext(reviewer, StaffRole.REVISOR, null, village.getId(), null, correlationId),
                new AuditEvent(action, "VISITOR_SUGGESTION", suggestionId, action),
                json.createObjectNode().put(STATUS, SuggestionStatus.SUBMITTED.name()).put(CURRENT_VALUE, before),
                json.createObjectNode().put(STATUS, suggestion.getStatus().name()).put(CURRENT_VALUE, after)
                        .put("fieldName", field).put("proposedValue", suggestion.getProposedValue())
                        .put("sourceType", suggestion.getSourceType().name()).put("sourceValue", suggestion.getSourceValue())
                        .put("note", input.note()));
        return new VisitorCorrectionReviewedResponse(suggestionId, village.getId(), suggestion.getStatus(),
                field, after, reviewer, now, input.note(), decisionLinks(village, suggestion.getStatus()));
    }

    /**
     * Rechecks the reviewed value under lock before applying the stored proposal.
     *
     * @param suggestion the locked correction
     * @param village its locked catalog record
     * @param expected the value shown to the Revisor
     * @param current the value at the start of this decision
     * @param now the decision timestamp
     */
    private void approve(VisitorSuggestion suggestion, Village village, String expected, String current, Instant now)
    {
        if (!Village.AdministrativeStatus.PUBLISHED.name().equals(village.getStatus()))
            throw new VisitorCorrectionDecisionException(VILLAGE_UNAVAILABLE);
        String field = suggestion.getFieldName();
        if (!VisitorSuggestion.supportsCorrectionField(field))
            throw new VisitorCorrectionDecisionException(INVALID_CORRECTION);
        if (!Objects.equals(current, expected))
            throw new VisitorCorrectionDecisionException(CURRENT_VALUE_CHANGED);

        try
        {
            String proposal = suggestion.getProposedValue();
            JsonNode value = VisitorSuggestion.isNumericCorrectionField(field)
                    ? json.getNodeFactory().numberNode(new BigDecimal(proposal))
                    : json.getNodeFactory().stringNode(proposal);
            content.applyVillageField(village, field, value, now);
        }
        catch (DataIntegrityViolationException | ReviewCycleException | NumberFormatException _)
        {
            throw new VisitorCorrectionDecisionException(INVALID_CORRECTION);
        }
    }

    /**
     * Reads the comparison value in the same text form as the queue response.
     *
     * @param village its catalog record
     * @param field the field selected by the visitor
     * @return the current value, or null when it is absent
     */
    private String currentValue(Village village, String field)
    {
        JsonNode fields = json.valueToTree(village);
        return fields.path(field).asString(null);
    }

    /**
     * Builds the queue, decided-status, and applicable public village links.
     *
     * @param village the catalog record
     * @param status the recorded outcome
     * @return the links shown after the decision
     */
    private static Map<String, ApiLink> decisionLinks(Village village, SuggestionStatus status)
    {
        var route = ApiNavigation.route(VisitorCorrectionController.class);
        Map<String, ApiLink> links = new LinkedHashMap<>();
        links.put("queue", ApiNavigation.get(route));
        links.put("reviewedSuggestions", ApiNavigation.get(route.queryParam(STATUS, status)));
        if (Village.AdministrativeStatus.PUBLISHED.name().equals(village.getStatus()))
            links.put("village", VillageNavigation.details(village.getId()));
        return Map.copyOf(links);
    }
}
