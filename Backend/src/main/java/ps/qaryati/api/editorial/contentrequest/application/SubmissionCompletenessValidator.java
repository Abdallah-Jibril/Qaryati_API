package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editorial.contentrequest.domain.*;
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
    private static final Map<TargetType, List<String>> REQUIRED = Map.of(
            TargetType.VILLAGE_NAME, List.of("name", "language", "type"),
            TargetType.POPULATION_RECORD, List.of("populationValue", "referenceYear", "recordType"),
            TargetType.HISTORICAL_EVENT, List.of("title", "description", "startYear", "datePrecision"),
            TargetType.LANDMARK, List.of("arabicName", "type", "description"),
            TargetType.HERITAGE_ITEM, List.of("arabicName", "type", "description"),
            TargetType.ECONOMIC_ACTIVITY, List.of("arabicName", "type", "description"),
            TargetType.PUBLIC_FACILITY, List.of("arabicName", "type"));

    private final ContentChangeValidator values;
    private final VillageTargetReader targets;
    private final SourceRepository sources;
    private final ObjectMapper json;

    public void validate(UUID villageId, List<ContentChange> changes, List<SourceCitation> citations)
    {
        List<FieldViolation> errors = new ArrayList<>();
        if (changes.isEmpty()) ContentChangeValidator.error(errors, "changes", "At least one change is required.");
        Set<UUID> sourceIds = new HashSet<>();
        citations.forEach(c -> sourceIds.add(c.getSourceId()));
        Set<UUID> existingSources = new HashSet<>();
        Map<String, ObjectNode> effective = new HashMap<>();
        if (!sourceIds.isEmpty()) sources.findAllById(sourceIds).forEach(s -> existingSources.add(s.getId()));
        for (int i = 0; i < changes.size(); i++)
        {
            ContentChange change = changes.get(i);
            String path = "changes[" + i + "]";
            if (citations.stream().noneMatch(citation -> change.getId().equals(citation.getContentChangeId())))
                ContentChangeValidator.error(errors, path + ".citations", "At least one supporting source is required.");
            if (change.getAppliedAt() != null)
                ContentChangeValidator.error(errors, path, "Applied changes cannot be submitted.");
            if (change.getOperation() == null)
            {
                ContentChangeValidator.error(errors, path + ".operation", "Unsupported change operation.");
                continue;
            }
            JsonNode proposed;
            try { proposed = json.readTree(change.getNewValue()); }
            catch (RuntimeException ex)
            {
                ContentChangeValidator.error(errors, path + ".newValue", "Invalid proposed value.");
                continue;
            }
            if (change.getOperation() == ChangeOperation.ADD)
            {
                if (change.getTargetType() == TargetType.VILLAGE || !proposed.isObject())
                    ContentChangeValidator.error(errors, path + ".newValue", "ADD requires a child record object.");
                else
                {
                    ObjectNode object = (ObjectNode) proposed;
                    for (String field : REQUIRED.getOrDefault(change.getTargetType(), List.of()))
                        if (missing(object.get(field)))
                            ContentChangeValidator.error(errors, path + ".newValue." + field, "Required for publication.");
                    object.properties().forEach(entry -> values.validateValue(change.getTargetType(), entry.getKey(),
                            entry.getValue(), false, path + ".newValue." + entry.getKey(), errors));
                    values.validateEffective(object, path + ".newValue", errors);
                    coordinates(object, path + ".newValue", errors);
                    if (targets.targetExists(change.getTargetType(), change.getTargetRecordId()))
                        ContentChangeValidator.error(errors, path + ".targetId", "ADD target already exists.");
                }
            }
            else
            {
                if (!values.fields(change.getTargetType()).contains(change.getFieldName()))
                    ContentChangeValidator.error(errors, path + ".fieldName", "Field is not editable for this target.");
                else values.validateValue(change.getTargetType(), change.getFieldName(), proposed, false,
                        path + ".newValue", errors);
                try
                {
                    String key = change.getTargetType() + ":" + change.getTargetRecordId();
                    ObjectNode content = effective.computeIfAbsent(key, ignored ->
                            targets.read(change.getTargetType(), change.getTargetRecordId(), villageId));
                    if (change.getFieldName() != null) content.set(change.getFieldName(), proposed);
                }
                catch (DraftException ex)
                { ContentChangeValidator.error(errors, path + ".targetId", "Target does not belong to this village."); }
            }
            for (SourceCitation citation : citations)
                if (change.getId().equals(citation.getContentChangeId()) && !existingSources.contains(citation.getSourceId()))
                    ContentChangeValidator.error(errors, path + ".citations", "Source not found.");
        }
        effective.forEach((key, content) -> {
            values.validateEffective(content, "changes[" + key + "]", errors);
            coordinates(content, "changes[" + key + "]", errors);
        });
        if (!errors.isEmpty()) throw DraftException.invalid(errors);
    }

    private static boolean missing(JsonNode value)
    { return value == null || value.isNull() || (value.isTextual() && value.asText().isBlank()); }

    private static void coordinates(ObjectNode object, String path, List<FieldViolation> errors)
    {
        if (missing(object.get("latitude")) != missing(object.get("longitude")))
            ContentChangeValidator.error(errors, path + ".coordinates", "Latitude and longitude must be supplied together.");
    }
}
