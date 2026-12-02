package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;
import ps.qaryati.api.shared.error.FieldViolation;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import java.util.*;

/** Validates the persisted proposal; draft-saving intentionally allows partial ADD objects. */
@Component
@RequiredArgsConstructor
public class SubmissionCompletenessValidator
{
    private static final String DESCRIPTION = "description";
    private static final String ARABIC_NAME = "arabicName";
    private static final String CHANGES_PREFIX = "changes[";
    private static final String NEW_VALUE = ".newValue";
    private static final Map<TargetType, List<String>> REQUIRED = Map.of(
            TargetType.VILLAGE_NAME, List.of("name", "language", "type"),
            TargetType.POPULATION_RECORD, List.of("populationValue", "referenceYear", "recordType"),
            TargetType.HISTORICAL_EVENT, List.of("title", DESCRIPTION, "startYear", "datePrecision"),
            TargetType.LANDMARK, List.of(ARABIC_NAME, "type", DESCRIPTION),
            TargetType.HERITAGE_ITEM, List.of(ARABIC_NAME, "type", DESCRIPTION),
            TargetType.ECONOMIC_ACTIVITY, List.of(ARABIC_NAME, "type", DESCRIPTION),
            TargetType.PUBLIC_FACILITY, List.of(ARABIC_NAME, "type"));

    private final ContentChangeValidator values;
    private final VillageTargetReader targets;
    private final SourceRepository sources;
    private final ObjectMapper json;

    /** Checks that the proposal has usable changes and sources before a review cycle can open. */
    public void validate(UUID villageId, List<ContentChange> changes, List<SourceCitation> citations)
    {
        List<FieldViolation> errors = new ArrayList<>();
        if (changes.isEmpty()) ContentChangeValidator.error(errors, "changes", "At least one change is required.");
        Set<UUID> existingSources = existingSources(citations);
        Map<String, ObjectNode> effective = new HashMap<>();
        for (int i = 0; i < changes.size(); i++)
            validateChange(villageId, changes.get(i), CHANGES_PREFIX + i + "]", citations, existingSources, effective, errors);
        effective.forEach((key, content) -> {
            values.validateEffective(content, CHANGES_PREFIX + key + "]", errors);
            coordinates(content, CHANGES_PREFIX + key + "]", errors);
        });
        if (!errors.isEmpty()) throw DraftException.invalid(errors);
    }

    /** Collects the referenced source IDs that still exist in the catalog. */
    private Set<UUID> existingSources(List<SourceCitation> citations)
    {
        Set<UUID> sourceIds = new HashSet<>();
        citations.forEach(c -> sourceIds.add(c.getSourceId()));
        Set<UUID> existing = new HashSet<>();
        if (!sourceIds.isEmpty()) sources.findAllById(sourceIds).forEach(s -> existing.add(s.getId()));
        return existing;
    }

    /** Checks a change's supporting citations, applied state, and proposed target values. */
    private void validateChange(UUID villageId, ContentChange change, String path, List<SourceCitation> citations,
                                Set<UUID> existingSources, Map<String, ObjectNode> effective, List<FieldViolation> errors)
    {
        if (citations.stream().noneMatch(citation -> change.getId().equals(citation.getContentChangeId())))
            ContentChangeValidator.error(errors, path + ".citations", "At least one supporting source is required.");
        if (change.getAppliedAt() != null)
            ContentChangeValidator.error(errors, path, "Applied changes cannot be submitted.");
        if (change.getOperation() == null)
        {
            ContentChangeValidator.error(errors, path + ".operation", "Unsupported change operation.");
            return;
        }
        JsonNode proposed = proposedValue(change, path, errors);
        if (proposed == null) return;
        if (change.getOperation() == ChangeOperation.ADD)
            validateAdd(change, proposed, path, errors);
        else
            validateUpdate(villageId, change, proposed, path, effective, errors);
        validateCitations(change, path, citations, existingSources, errors);
    }

    /** Parses the stored value and reports malformed JSON against the change. */
    private JsonNode proposedValue(ContentChange change, String path, List<FieldViolation> errors)
    {
        try { return json.readTree(change.getNewValue()); }
        catch (RuntimeException _)
        {
            ContentChangeValidator.error(errors, path + NEW_VALUE, "Invalid proposed value.");
            return null;
        }
    }

    /** Checks the required fields and coordinate pair for a proposed child record. */
    private void validateAdd(ContentChange change, JsonNode proposed, String path, List<FieldViolation> errors)
    {
        if (change.getTargetType() == TargetType.VILLAGE || !proposed.isObject())
        {
            ContentChangeValidator.error(errors, path + NEW_VALUE, "ADD requires a child record object.");
            return;
        }
        ObjectNode object = (ObjectNode) proposed;
        for (String field : REQUIRED.getOrDefault(change.getTargetType(), List.of()))
            if (missing(object.get(field)))
                ContentChangeValidator.error(errors, path + NEW_VALUE + "." + field, "Required for publication.");
        object.properties().forEach(entry -> values.validateValue(change.getTargetType(), entry.getKey(),
                entry.getValue(), false, path + NEW_VALUE + "." + entry.getKey(), errors));
        values.validateEffective(object, path + NEW_VALUE, errors);
        coordinates(object, path + NEW_VALUE, errors);
        if (targets.targetExists(change.getTargetType(), change.getTargetRecordId()))
            ContentChangeValidator.error(errors, path + ".targetId", "ADD target already exists.");
    }

    /** Validates the proposed field and checks the effective child record after the edit. */
    private void validateUpdate(UUID villageId, ContentChange change, JsonNode proposed, String path,
                                Map<String, ObjectNode> effective, List<FieldViolation> errors)
    {
        if (!values.fields(change.getTargetType()).contains(change.getFieldName()))
            ContentChangeValidator.error(errors, path + ".fieldName", "Field is not editable for this target.");
        else values.validateValue(change.getTargetType(), change.getFieldName(), proposed, false, path + NEW_VALUE, errors);
        try
        {
            String key = change.getTargetType() + ":" + change.getTargetRecordId();
            ObjectNode content = effective.computeIfAbsent(key, ignored ->
                    targets.read(change.getTargetType(), change.getTargetRecordId(), villageId));
            if (change.getFieldName() != null) content.set(change.getFieldName(), proposed);
        }
        catch (DraftException _)
        { ContentChangeValidator.error(errors, path + ".targetId", "Target does not belong to this village."); }
    }

    /** Reports citations whose referenced sources no longer exist. */
    private static void validateCitations(ContentChange change, String path, List<SourceCitation> citations,
                                          Set<UUID> existingSources, List<FieldViolation> errors)
    {
        for (SourceCitation citation : citations)
            if (change.getId().equals(citation.getContentChangeId()) && !existingSources.contains(citation.getSourceId()))
                ContentChangeValidator.error(errors, path + ".citations", "Source not found.");
    }

    /** Treats absent, null, and blank text values as missing. */
    private static boolean missing(JsonNode value)
    { return value == null || value.isNull() || (value.isTextual() && value.asText().isBlank()); }

    /** Reports an incomplete coordinate pair on the effective record. */
    private static void coordinates(ObjectNode object, String path, List<FieldViolation> errors)
    {
        if (missing(object.get("latitude")) != missing(object.get("longitude")))
            ContentChangeValidator.error(errors, path + ".coordinates", "Latitude and longitude must be supplied together.");
    }
}
