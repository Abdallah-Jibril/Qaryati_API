package ps.qaryati.api.editorial.contentrequest.application;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.editorial.contentrequest.infrastructure.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.infrastructure.*;
import ps.qaryati.api.shared.error.FieldViolation;
import tools.jackson.databind.*;
import tools.jackson.databind.node.ObjectNode;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class VillageDraftService
{
    private final VillageContentRequestRepository requests;
    private final ContentChangeRepository changes;
    private final SourceCitationRepository citations;
    private final SourceRepository sources;
    private final VillageTargetReader targets;
    private final ContentChangeValidator validator;
    private final Validator beanValidator;
    private final VillageDraftMapper responses;
    private final ObjectMapper json;
    private final AuditLogWriter audit;

    private record Target(TargetType type, UUID id) {}
    private record Key(Target target, String field) {}
    private record Plan(VillageChangeRequest input, ContentChange existing, JsonNode baseline,
                        JsonNode proposed, String reason, List<SourceCitationRequest> citations, String path) {}

    public record SaveResult(boolean created, VillageDraftResponse draft) {}

    public SaveResult save(UUID owner, UUID villageId, SaveVillageDraftRequest input, String correlation)
    {
        if ((input.requestId() == null) != (input.expectedVersion() == null))
            throw DraftException.invalid("expectedVersion", "requestId and expectedVersion must be supplied together.");
        if (input.expectedVersion() != null && input.expectedVersion() < 0)
            throw DraftException.invalid("expectedVersion", "Version must be non-negative.");
        boolean created = input.requestId() == null;
        VillageContentRequest root;
        VillageDraftSummaryResponse previous = null;
        if (created)
        {
            targets.requireEditableVillage(villageId);
            if (requests.existsByAssignedEditorIdAndVillageIdAndStatus(owner, villageId, "DRAFT"))
                throw DraftException.conflict("QRY-EDT-DRAFT-EXISTS");
            root = requests.saveAndFlush(new VillageContentRequest(villageId, owner));
        }
        else
        {
            root = owned(owner, input.requestId());
            if (!root.getVillageId().equals(villageId)) throw DraftException.notFound();
            VillageDraftQueryService.requireDraft(root);
            targets.requireEditableVillage(villageId);
            previous = responses.summary(root);
            claim(owner, root.getId(), input.expectedVersion());
            root = owned(owner, root.getId());
        }
        List<ContentChange> current = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(root.getId());
        List<SourceCitation> refs = loadCitations(current);
        var before = previous == null ? null : snapshot(previous, current, refs);
        List<Plan> plans = prepare(villageId, input.changes(), current);
        for (Plan plan : plans) apply(owner, root, plan, current, refs, correlation);
        changes.flush();
        citations.flush();
        audit.write(owner, villageId, root.getId(), created ? "CONTENT_REQUEST_CREATED" : "CONTENT_REQUEST_UPDATED",
                "VILLAGE_CONTENT_REQUEST", root.getId(), before,
                responses.draft(root, current, refs), created ? "DRAFT_CREATED" : "DRAFT_UPDATED", correlation);
        return new SaveResult(created, responses.draft(root, current, refs));
    }

    public VillageDraftResponse remove(UUID owner, UUID requestId, UUID changeId, long version, String correlation)
    {
        if (version < 0) throw DraftException.invalid("expectedVersion", "Version must be non-negative.");
        VillageContentRequest root = owned(owner, requestId);
        VillageDraftQueryService.requireDraft(root);
        targets.requireEditableVillage(root.getVillageId());
        var previous = responses.summary(root);
        claim(owner, requestId, version);
        root = owned(owner, requestId);
        List<ContentChange> current = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        ContentChange change = current.stream().filter(c -> changeId.equals(c.getId())).findFirst()
                .orElseThrow(DraftException::notFound);
        if (change.getAppliedAt() != null) throw DraftException.conflict("QRY-EDT-CHANGE-APPLIED");
        List<SourceCitation> refs = loadCitations(current);
        var before = snapshot(previous, current, refs);
        cancel(owner, root, change, current, refs, "CHANGE_REMOVED", correlation);
        changes.flush();
        citations.flush();
        var after = responses.draft(root, current, refs);
        audit.write(owner, root.getVillageId(), requestId, "CONTENT_REQUEST_UPDATED", "VILLAGE_CONTENT_REQUEST",
                requestId, before, after, "DRAFT_UPDATED", correlation);
        return after;
    }

    private VillageContentRequest owned(UUID owner, UUID id)
    {
        return requests.findByIdAndAssignedEditorId(id, owner).orElseThrow(DraftException::notFound);
    }
    private VillageDraftResponse snapshot(VillageDraftSummaryResponse root, List<ContentChange> current,
                                         List<SourceCitation> refs)
    {
        return new VillageDraftResponse(root.requestId(), root.villageId(), root.status(), root.version(),
                current.stream().map(c -> responses.change(c, references(refs, c.getId()))).toList(),
                root.createdAt(), root.updatedAt());
    }
    private void claim(UUID owner, UUID id, long version)
    {
        if (requests.claimVersion(id, owner, version) != 1)
            throw DraftException.conflict("QRY-EDT-STALE-VERSION");
    }
    private List<SourceCitation> loadCitations(List<ContentChange> current)
    {
        return current.isEmpty() ? new ArrayList<>() : new ArrayList<>(
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(current.stream().map(ContentChange::getId).toList()));
    }

    private List<Plan> prepare(UUID villageId, List<VillageChangeRequest> input, List<ContentChange> current)
    {
        List<FieldViolation> errors = new ArrayList<>();
        Map<Key, ContentChange> existing = new HashMap<>();
        for (ContentChange change : current)
        {
            if (change.getAppliedAt() != null) throw DraftException.conflict("QRY-EDT-CHANGE-APPLIED");
            existing.put(key(change), change);
        }
        Set<Key> seen = new HashSet<>();
        Map<Target, ObjectNode> baselines = new HashMap<>();
        Map<Target, ObjectNode> effective = new HashMap<>();
        List<Plan> plans = new ArrayList<>();
        for (int i = 0; i < input.size(); i++)
        {
            var c = input.get(i);
            String path = "changes[" + i + "]";
            if (c == null || c.targetType() == null || c.targetId() == null)
            { ContentChangeValidator.error(errors, path, "targetType and targetId are required."); continue; }
            Target target = new Target(c.targetType(), c.targetId());
            boolean add = c.operation() == ChangeOperation.ADD;
            Key key = new Key(target, add ? null : c.fieldName());
            if (!seen.add(key)) { ContentChangeValidator.error(errors, path, "Duplicate proposed change."); continue; }
            ContentChange previous = existing.get(key);
            if (previous != null && previous.getOperation() != c.operation())
            { ContentChangeValidator.error(errors, path, "Operation does not match the existing change."); continue; }
            if (add && (c.targetType() == TargetType.VILLAGE || c.fieldName() != null))
            { ContentChangeValidator.error(errors, path, "ADD supports child records only, with no fieldName."); continue; }
            if (!add && !validator.fields(c.targetType()).contains(c.fieldName()))
            { ContentChangeValidator.error(errors, path + ".fieldName", "Field is not editable for this target."); continue; }
            ObjectNode baseline;
            if (add)
            {
                if (previous == null && targets.targetExists(c.targetType(), c.targetId()))
                { ContentChangeValidator.error(errors, path + ".targetId", "ADD target already exists."); continue; }
                baseline = json.createObjectNode();
            }
            else
            {
                try
                {
                    baseline = baselines.computeIfAbsent(target, t -> targets.read(t.type(), t.id(), villageId));
                }
                catch (DraftException ex)
                { ContentChangeValidator.error(errors, path + ".targetId", "Target does not belong to this village."); continue; }
            }
            ObjectNode composed = effective.computeIfAbsent(target, t ->
            {
                ObjectNode result = baseline.deepCopy();
                for (ContentChange old : current)
                    if (key(old).target().equals(t))
                    {
                        if (old.getOperation() == ChangeOperation.ADD) result.setAll((ObjectNode) json.readTree(old.getNewValue()));
                        else result.set(old.getFieldName(), json.readTree(old.getNewValue()));
                    }
                return result;
            });
            JsonNode value = c.newValue();
            if (value == null)
            {
                if (previous == null && !add)
                { ContentChangeValidator.error(errors, path + ".newValue", "A new UPDATE requires a value."); continue; }
                value = previous == null ? json.createObjectNode() : json.readTree(previous.getNewValue());
            }
            if (add)
            {
                if (!value.isObject())
                { ContentChangeValidator.error(errors, path + ".newValue", "ADD requires a partial object."); continue; }
                ObjectNode merged = composed.deepCopy();
                for (var field : value.properties())
                {
                    validator.validateValue(c.targetType(), field.getKey(), field.getValue(), true,
                            path + ".newValue." + field.getKey(), errors);
                    merged.set(field.getKey(), field.getValue());
                    checkGovernorate(field.getKey(), field.getValue(), path, errors);
                }
                value = merged;
                composed.setAll(merged);
            }
            else
            {
                validator.validateValue(c.targetType(), c.fieldName(), value, false, path + ".newValue", errors);
                checkGovernorate(c.fieldName(), value, path, errors);
                composed.set(c.fieldName(), value);
            }
            String reason = c.changeReason() == null && previous != null ? previous.getChangeReason()
                    : ContentChangeValidator.optionalText(c.changeReason(), path + ".changeReason", errors);
            List<SourceCitationRequest> references = parseCitations(c.citations(), path + ".citations", errors);
            plans.add(new Plan(c, previous, add ? null : baseline.path(c.fieldName()), value, reason, references, path));
        }
        for (var entry : effective.entrySet())
            validator.validateEffective(entry.getKey().type(), entry.getValue(),
                    "changes[" + entry.getKey().type() + ":" + entry.getKey().id() + "]", errors);
        Set<UUID> sourceIds = new HashSet<>();
        for (Plan plan : plans)
            if (plan.citations() != null) plan.citations().forEach(c -> sourceIds.add(c.sourceId()));
        Set<UUID> found = new HashSet<>();
        if (!sourceIds.isEmpty()) sources.findAllById(sourceIds).forEach(s -> found.add(s.getId()));
        for (Plan plan : plans)
            if (plan.citations() != null)
                for (int i = 0; i < plan.citations().size(); i++)
                    if (!found.contains(plan.citations().get(i).sourceId()))
                        ContentChangeValidator.error(errors, plan.path() + ".citations[" + i + "].sourceId", "Source not found.");
        if (!errors.isEmpty()) throw DraftException.invalid(errors);
        return plans;
    }

    private void checkGovernorate(String field, JsonNode value, String path, List<FieldViolation> errors)
    {
        if (!"governorateId".equals(field) || value == null || !value.isTextual()) return;
        try
        {
            if (!targets.governorateExists(UUID.fromString(value.asText())))
                ContentChangeValidator.error(errors, path + ".newValue", "Governorate not found.");
        }
        catch (IllegalArgumentException ignored) { /* Type/format error is collected by the value validator. */ }
    }

    private List<SourceCitationRequest> parseCitations(JsonNode node, String path, List<FieldViolation> errors)
    {
        if (node == null) return null;
        if (!node.isArray() || node.size() > 100)
        { ContentChangeValidator.error(errors, path, "Expected an array of at most 100 citations."); return List.of(); }
        List<SourceCitationRequest> result = new ArrayList<>();
        Set<List<Object>> seen = new HashSet<>();
        for (int i = 0; i < node.size(); i++)
        {
            JsonNode item = node.get(i);
            String at = path + "[" + i + "]";
            if (!item.isObject())
            { ContentChangeValidator.error(errors, at, "Expected a citation object."); continue; }
            Set<String> allowed = Set.of("sourceId", "pageNumber", "sectionName", "referenceNote");
            for (var prop : item.properties())
                if (!allowed.contains(prop.getKey())) ContentChangeValidator.error(errors, at + "." + prop.getKey(), "Unknown field.");
            UUID source;
            try
            {
                JsonNode id = item.path("sourceId");
                if (!id.isTextual()) throw new IllegalArgumentException();
                source = UUID.fromString(id.asText());
                if (!source.toString().equalsIgnoreCase(id.asText())) throw new IllegalArgumentException();
            }
            catch (IllegalArgumentException ex)
            { ContentChangeValidator.error(errors, at + ".sourceId", "A valid source UUID is required."); continue; }
            String page = ContentChangeValidator.optionalText(item.get("pageNumber"), at + ".pageNumber", errors);
            String section = ContentChangeValidator.optionalText(item.get("sectionName"), at + ".sectionName", errors);
            String note = ContentChangeValidator.optionalText(item.get("referenceNote"), at + ".referenceNote", errors);
            SourceCitationRequest citation = new SourceCitationRequest(source, page, section, note);
            for (var violation : beanValidator.validate(citation))
                ContentChangeValidator.error(errors, at + "." + violation.getPropertyPath(), violation.getMessage());
            if (!seen.add(List.of(source, page == null ? "" : page, section == null ? "" : section)))
                ContentChangeValidator.error(errors, at, "Duplicate source reference.");
            result.add(citation);
        }
        return result;
    }

    private void apply(UUID owner, VillageContentRequest root, Plan plan, List<ContentChange> current,
                       List<SourceCitation> refs, String correlation)
    {
        var input = plan.input();
        ContentChange change = plan.existing();
        if (input.operation() == ChangeOperation.UPDATE && equalValue(plan.baseline(), plan.proposed()))
        {
            if (change != null) cancel(owner, root, change, current, refs, "EQUALS_PUBLISHED", correlation);
            return;
        }
        var before = change == null ? null : responses.change(change, references(refs, change.getId()));
        if (change == null)
        {
            change = changes.save(new ContentChange(root.getId(), input.operation(), input.targetType(), input.targetId(),
                    input.fieldName(), plan.baseline() == null ? null : plan.baseline().toString(),
                    plan.proposed().toString(), plan.reason()));
            current.add(change);
        }
        else change.revise(plan.proposed().toString(), plan.reason());
        if (plan.citations() != null) replaceCitations(owner, root, change, plan.citations(), refs, correlation);
        audit.write(owner, root.getVillageId(), root.getId(), "CONTENT_REQUEST_UPDATED", "CONTENT_CHANGE", change.getId(),
                before, responses.change(change, references(refs, change.getId())),
                before == null ? "CHANGE_ADDED" : "CHANGE_UPDATED", correlation);
    }

    private void replaceCitations(UUID owner, VillageContentRequest root, ContentChange change,
                                  List<SourceCitationRequest> proposed, List<SourceCitation> refs, String correlation)
    {
        List<SourceCitation> old = references(refs, change.getId());
        Set<SourceCitation> retained = new HashSet<>();
        for (SourceCitationRequest request : proposed)
        {
            SourceCitation match = old.stream().filter(c -> sameReference(c, request)).findFirst().orElse(null);
            var before = match == null ? null : responses.citation(match);
            if (match == null)
            {
                match = citations.save(new SourceCitation(change.getId(), request.sourceId(), request.pageNumber(),
                        request.sectionName(), request.referenceNote()));
                refs.add(match);
            }
            else match.reviseNote(request.referenceNote());
            retained.add(match);
            if (!Objects.equals(before, responses.citation(match)))
                audit.write(owner, root.getVillageId(), root.getId(), "CONTENT_REQUEST_UPDATED", "SOURCE_CITATION",
                        match.getId(), before, responses.citation(match), before == null ? "CITATION_ATTACHED" : "CITATION_UPDATED", correlation);
        }
        for (SourceCitation removed : old)
            if (!retained.contains(removed))
            {
                auditCitationRemoval(owner, root, removed, correlation);
                citations.deleteAll(List.of(removed));
                refs.remove(removed);
            }
    }

    private void cancel(UUID owner, VillageContentRequest root, ContentChange change, List<ContentChange> current,
                        List<SourceCitation> refs, String event, String correlation)
    {
        var oldRefs = references(refs, change.getId());
        audit.write(owner, root.getVillageId(), root.getId(), "CONTENT_REQUEST_UPDATED", "CONTENT_CHANGE", change.getId(),
                responses.change(change, oldRefs), null, event, correlation);
        oldRefs.forEach(c -> auditCitationRemoval(owner, root, c, correlation));
        citations.deleteAll(oldRefs);
        refs.removeAll(oldRefs);
        changes.delete(change);
        current.remove(change);
    }
    private void auditCitationRemoval(UUID owner, VillageContentRequest root, SourceCitation citation, String correlation)
    {
        audit.write(owner, root.getVillageId(), root.getId(), "CONTENT_REQUEST_UPDATED", "SOURCE_CITATION", citation.getId(),
                responses.citation(citation), null, "CITATION_REMOVED", correlation);
    }
    private static boolean sameReference(SourceCitation citation, SourceCitationRequest request)
    {
        return citation.getSourceId().equals(request.sourceId()) && Objects.equals(citation.getPageNumber(), request.pageNumber())
                && Objects.equals(citation.getSectionName(), request.sectionName());
    }
    private static List<SourceCitation> references(List<SourceCitation> refs, UUID change)
    { return refs.stream().filter(c -> c.getContentChangeId().equals(change)).toList(); }
    private static Key key(ContentChange c)
    { return new Key(new Target(c.getTargetType(), c.getTargetRecordId()), c.getFieldName()); }
    static boolean equalValue(JsonNode left, JsonNode right)
    {
        if (left.isNumber() && right.isNumber()) return left.decimalValue().compareTo(right.decimalValue()) == 0;
        return left.equals(right);
    }
}
