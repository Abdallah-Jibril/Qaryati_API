package ps.qaryati.api.editor.villagedraft.application;

import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.reference.source.infrastructure.*;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.error.FieldViolation;
import tools.jackson.databind.*;
import tools.jackson.databind.node.ObjectNode;
import java.util.*;

/** Coordinates editor-owned draft changes and citations and records mutations with the draft version and audit event. */
@Service
@RequiredArgsConstructor
@Transactional
public class VillageDraftService
{
    private static final String EXPECTED_VERSION = "expectedVersion";
    private static final String NON_NEGATIVE_VERSION = "Version must be non-negative.";
    private static final String CONTENT_REQUEST_UPDATED = "CONTENT_REQUEST_UPDATED";
    private static final String VILLAGE_CONTENT_REQUEST = "VILLAGE_CONTENT_REQUEST";
    private static final String CHANGE_APPLIED = "QRY-EDT-CHANGE-APPLIED";
    private static final String DRAFT_UPDATED = "DRAFT_UPDATED";
    private static final String STALE_VERSION = "QRY-EDT-STALE-VERSION";
    private static final String NEW_VALUE_PATH = ".newValue";
    private static final String DRAFT = "DRAFT";
    private static final String REJECTED = "REJECTED";
    private static final String NOT_DRAFT = "QRY-EDT-NOT-DRAFT";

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
    private final StaffUserRepository staffUsers;
    private final AssignedNewVillageRepository assignedNewVillages;
    private final CitationAssessmentHistoryRepository assessmentHistory;

    /**
     * Type and identifier of the record addressed by a draft change.
     *
     * @param type the type supplied to this operation
     * @param id the identifier of the requested record
     */
    private record Target(TargetType type, UUID id) {}
    /**
     * Target and field that uniquely identify a proposed edit within a draft.
     *
     * @param target the record or location addressed by the operation
     * @param field the field supplied to this operation
     */
    private record Key(Target target, String field) {}
    /**
     * Validated change and sources prepared before the draft mutation.
     *
     * @param input the input supplied to this operation
     * @param existing the existing supplied to this operation
     * @param baseline the baseline supplied to this operation
     * @param proposed the proposed supplied to this operation
     * @param reason the reason recorded for the action
     * @param citations the citations included in this operation
     * @param path the path supplied to this operation
     */
    private record Plan(VillageChangeRequest input, ContentChange existing, JsonNode baseline,
                        JsonNode proposed, String reason, List<SourceCitationRequest> citations, String path) {}

    /**
     * Updated draft and whether the operation created a new request.
     *
     * @param created the created supplied to this operation
     * @param draft the draft supplied to this operation
     */
    public record SaveResult(boolean created, VillageDraftResponse draft) {}

    /**
     * Validates and applies proposed changes and citations to an owner-scoped draft in one transaction.
     *
     * @param owner the editor who owns the request
     * @param villageId the village ID
     * @param input the input supplied to this operation
     * @param correlation the correlation identifier for tracing the request
     * @return the resulting save result
     */
    public SaveResult save(UUID owner, UUID villageId, SaveVillageDraftRequest input, String correlation)
    {
        if ((input.requestId() == null) != (input.expectedVersion() == null))
            throw DraftException.invalid(EXPECTED_VERSION, "requestId and expectedVersion must be supplied together.");
        if (input.expectedVersion() != null && input.expectedVersion() < 0)
            throw DraftException.invalid(EXPECTED_VERSION, NON_NEGATIVE_VERSION);
        boolean created = input.requestId() == null;
        VillageContentRequest root;
        VillageDraftSummaryResponse previous = null;
        if (created)
            root = createDraft(owner, villageId);
        else
        {
            root = owned(owner, input.requestId());
            if (!root.getVillageId().equals(villageId)) throw DraftException.notFound();
            requireEditableProposal(root, "UPDATE_VILLAGE");
            targets.requireEditableVillage(villageId);
            previous = responses.summary(root);
            if (REJECTED.equals(root.getStatus())) claimRejected(owner, root.getId(), input.expectedVersion());
            else claim(owner, root.getId(), input.expectedVersion());
            root = owned(owner, root.getId());
        }
        List<ContentChange> current = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(root.getId());
        List<SourceCitation> refs = loadCitations(current);
        requireAssessmentHistoryPreserved(root, refs);
        var before = previous == null ? null : snapshot(previous, current, refs);
        List<Plan> plans = prepare(villageId, input.changes(), current);
        for (Plan plan : plans) apply(owner, root, plan, current, refs, correlation);
        changes.flush();
        citations.flush();
        audit.write(new AuditContext(owner, villageId, root.getId(), correlation),
                new AuditEvent(created ? "CONTENT_REQUEST_CREATED" : CONTENT_REQUEST_UPDATED,
                        VILLAGE_CONTENT_REQUEST, root.getId(), created ? "DRAFT_CREATED" : DRAFT_UPDATED),
                before, responses.draft(root, current, refs));
        return new SaveResult(created, responses.draft(root, current, refs));
    }

    private VillageContentRequest createDraft(UUID owner, UUID villageId)
    {
        // Use the same account lock as role changes before assigning new work.
        staffUsers.findLockedById(owner)
                .filter(StaffUser::isActive)
                .filter(user -> user.getRole() == StaffRole.EDITOR)
                .orElseThrow(() -> new AccessDeniedException("An active editor is required."));
        targets.requireEditableVillage(villageId);
        if (requests.existsByAssignedEditorIdAndVillageIdAndStatus(owner, villageId, DRAFT))
            throw DraftException.conflict("QRY-EDT-DRAFT-EXISTS");
        return requests.saveAndFlush(new VillageContentRequest(villageId, owner));
    }

    /** Completes an Admin-created assignment as a proposal; the village stays unpublished. */
    public VillageDraftResponse saveAssignedNewVillage(UUID owner, UUID requestId,
                                                        SaveVillageDraftRequest input, String correlation)
    {
        if (input.requestId() != null && !input.requestId().equals(requestId))
            throw DraftException.invalid("requestId", "Request ID must match the assigned draft.");
        if (input.expectedVersion() == null || input.expectedVersion() < 0)
            throw DraftException.invalid(EXPECTED_VERSION, NON_NEGATIVE_VERSION);
        VillageContentRequest root = owned(owner, requestId);
        requireEditableProposal(root, "NEW_VILLAGE");
        targets.requireAssignedDraftVillage(root.getVillageId());
        var previous = responses.summary(root);
        if ((REJECTED.equals(root.getStatus())
                ? assignedNewVillages.claimRejectedVersion(requestId, owner, input.expectedVersion())
                : assignedNewVillages.claimVersion(requestId, owner, input.expectedVersion())) != 1)
            throw DraftException.conflict(STALE_VERSION);
        root = owned(owner, requestId);
        List<ContentChange> current = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        List<SourceCitation> refs = loadCitations(current);
        requireAssessmentHistoryPreserved(root, refs);
        var before = snapshot(previous, current, refs);
        List<Plan> plans = prepare(root.getVillageId(), input.changes(), current);
        for (Plan plan : plans) apply(owner, root, plan, current, refs, correlation);
        changes.flush();
        citations.flush();
        var after = responses.draft(root, current, refs);
        audit.write(new AuditContext(owner, root.getVillageId(), requestId, correlation),
                new AuditEvent(CONTENT_REQUEST_UPDATED, VILLAGE_CONTENT_REQUEST, requestId, DRAFT_UPDATED),
                before, after);
        return after;
    }

    /** Requires an open draft created for an assigned new village. */
    static void requireAssignedNewVillage(VillageContentRequest request)
    {
        if (!"NEW_VILLAGE".equals(request.getType()) || !DRAFT.equals(request.getStatus()))
            throw DraftException.conflict(NOT_DRAFT);
    }

    private static void requireEditableProposal(VillageContentRequest request, String type)
    {
        if (!type.equals(request.getType())
                || !(DRAFT.equals(request.getStatus()) || REJECTED.equals(request.getStatus())))
            throw DraftException.conflict(NOT_DRAFT);
    }

    private void claimRejected(UUID owner, UUID id, long version)
    {
        if (requests.claimRejectedVersion(id, owner, version) != 1)
            throw DraftException.conflict(STALE_VERSION);
    }

    private void requireAssessmentHistoryPreserved(VillageContentRequest root, List<SourceCitation> refs)
    {
        if (REJECTED.equals(root.getStatus())
                && refs.stream().anyMatch(c -> c.getEvidenceStatus() != EvidenceStatus.PENDING)
                && !assessmentHistory.canReplaceCurrentAssessments(root.getId(), root.getCurrentReviewCycle()))
            throw DraftException.conflict("QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION");
    }

    /**
     * Removes a change from the owned draft after claiming the expected version.
     *
     * @param owner the editor who owns the request
     * @param requestId the content request ID
     * @param changeId the proposed change ID
     * @param version the record version used for optimistic concurrency
     * @param correlation the correlation identifier for tracing the request
     * @return the resulting village draft response
     */
    public VillageDraftResponse remove(UUID owner, UUID requestId, UUID changeId, long version, String correlation)
    {
        if (version < 0) throw DraftException.invalid(EXPECTED_VERSION, NON_NEGATIVE_VERSION);
        VillageContentRequest root = owned(owner, requestId);
        VillageDraftQueryService.requireDraft(root);
        targets.requireEditableVillage(root.getVillageId());
        var previous = responses.summary(root);
        claim(owner, requestId, version);
        root = owned(owner, requestId);
        List<ContentChange> current = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        ContentChange change = current.stream().filter(c -> changeId.equals(c.getId())).findFirst()
                .orElseThrow(DraftException::notFound);
        if (change.getAppliedAt() != null) throw DraftException.conflict(CHANGE_APPLIED);
        List<SourceCitation> refs = loadCitations(current);
        var before = snapshot(previous, current, refs);
        cancel(owner, root, change, current, refs, "CHANGE_REMOVED", correlation);
        changes.flush();
        citations.flush();
        var after = responses.draft(root, current, refs);
        audit.write(new AuditContext(owner, root.getVillageId(), requestId, correlation),
                new AuditEvent(CONTENT_REQUEST_UPDATED, VILLAGE_CONTENT_REQUEST, requestId, DRAFT_UPDATED),
                before, after);
        return after;
    }

    /**
     * Deletes an editor-owned draft if it has never been submitted and its expected version matches.
     *
     * @param owner the editor who owns the request
     * @param requestId the content request ID
     * @param version the record version used for optimistic concurrency
     * @param correlation the correlation identifier for tracing the request
     */
    public void deleteDraft(UUID owner, UUID requestId, long version, String correlation)
    {
        if (version < 0) throw DraftException.invalid(EXPECTED_VERSION, NON_NEGATIVE_VERSION);
        // EDT-05 specifies 403 for another editor; EDT-04 intentionally keeps its 404 policy.
        VillageContentRequest root = requests.findById(requestId).orElseThrow(DraftException::notFound);
        if (!owner.equals(root.getAssignedEditorId()))
            throw new DraftException(org.springframework.http.HttpStatus.FORBIDDEN,
                    "QRY-EDT-FORBIDDEN", "Editor does not own this draft.");
        VillageDraftQueryService.requireDraft(root);
        if (!owner.equals(root.getCreatedByStaffId()))
            throw DraftException.conflict(NOT_DRAFT);
        if (root.getCurrentReviewCycle() != 0 || requests.hasReviewHistory(requestId))
            throw DraftException.conflict("QRY-EDT-REVIEW-HISTORY");
        var previous = responses.summary(root);
        claim(owner, requestId, version);
        root = owned(owner, requestId);
        var current = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        if (current.stream().anyMatch(c -> c.getAppliedAt() != null))
            throw DraftException.conflict(CHANGE_APPLIED);
        var before = snapshot(previous, current, loadCitations(current));
        // The deleted request cannot remain an FK target. entity_id retains its UUID.
        audit.write(new AuditContext(owner, StaffRole.EDITOR,
                        null, root.getVillageId(), null, correlation),
                new AuditEvent("CONTENT_REQUEST_DELETED", VILLAGE_CONTENT_REQUEST, requestId, "DRAFT_DELETED"),
                before, null);
        if (requests.deleteClaimed(requestId, owner, root.getVersion()) != 1)
            throw DraftException.conflict(STALE_VERSION);
    }

    /**
     * Loads a draft only when it belongs to the requesting editor.
     *
     * @param owner the editor who owns the request
     * @param id the identifier of the requested record
     * @return the resulting village content request
     */
    private VillageContentRequest owned(UUID owner, UUID id)
    {
        return requests.findByIdAndAssignedEditorId(id, owner).orElseThrow(DraftException::notFound);
    }
    /**
     * Maps the current draft and its citations into the response used by the editor.
     *
     * @param root the root supplied to this operation
     * @param current the current included in this operation
     * @param refs the refs included in this operation
     * @return the resulting village draft response
     */
    private VillageDraftResponse snapshot(VillageDraftSummaryResponse root, List<ContentChange> current,
                                         List<SourceCitation> refs)
    {
        return new VillageDraftResponse(root.requestId(), root.villageId(), root.status(), root.version(),
                current.stream().map(c -> responses.change(c, references(refs, c.getId()))).toList(),
                root.createdAt(), root.updatedAt());
    }
    /**
     * Claims the requested version before applying a draft mutation.
     *
     * @param owner the editor who owns the request
     * @param id the identifier of the requested record
     * @param version the record version used for optimistic concurrency
     */
    private void claim(UUID owner, UUID id, long version)
    {
        if (requests.claimVersion(id, owner, version) != 1)
            throw DraftException.conflict(STALE_VERSION);
    }
    /**
     * Groups the persisted source citations by proposed change ID.
     *
     * @param current the current included in this operation
     * @return the matching results in response order
     */
    private List<SourceCitation> loadCitations(List<ContentChange> current)
    {
        return current.isEmpty() ? new ArrayList<>() : new ArrayList<>(
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(current.stream().map(ContentChange::getId).toList()));
    }

    /** Validation results collected before a draft write. */
    private static final class Preparation
    {
        private final UUID villageId;
        private final List<ContentChange> current;
        private final List<FieldViolation> errors = new ArrayList<>();
        private final Map<Key, ContentChange> existing = new HashMap<>();
        private final Set<Key> seen = new HashSet<>();
        private final Map<Target, ObjectNode> baselines = new HashMap<>();
        private final Map<Target, ObjectNode> effective = new HashMap<>();

        /**
         * Creates a preparation with its required collaborators or values.
         *
         * @param villageId the village ID
         * @param current the current included in this operation
         */
        private Preparation(UUID villageId, List<ContentChange> current)
        {
            this.villageId = villageId;
            this.current = current;
            for (ContentChange change : current)
            {
                if (change.getAppliedAt() != null) throw DraftException.conflict(CHANGE_APPLIED);
                existing.put(key(change), change);
            }
        }
    }

    /**
     * Validates the proposed changes before claiming and updating the draft.
     *
     * @param villageId the village ID
     * @param input the input included in this operation
     * @param current the current included in this operation
     * @return the matching results in response order
     */
    private List<Plan> prepare(UUID villageId, List<VillageChangeRequest> input, List<ContentChange> current)
    {
        Preparation state = new Preparation(villageId, current);
        List<Plan> plans = new ArrayList<>();
        for (int i = 0; i < input.size(); i++)
        {
            Plan plan = prepareChange(input.get(i), "changes[" + i + "]", state);
            if (plan != null) plans.add(plan);
        }
        for (var entry : state.effective.entrySet())
            validator.validateEffective(entry.getValue(),
                    "changes[" + entry.getKey().type() + ":" + entry.getKey().id() + "]", state.errors);
        validateSources(plans, state.errors);
        if (!state.errors.isEmpty()) throw DraftException.invalid(state.errors);
        return plans;
    }

    /**
     * Validates a proposed edit and prepares the mutation and its reference changes.
     *
     * @param input the input supplied to this operation
     * @param path the path supplied to this operation
     * @param state the state supplied to this operation
     * @return the resulting plan
     */
    private Plan prepareChange(VillageChangeRequest input, String path, Preparation state)
    {
        if (input == null || input.targetType() == null || input.targetId() == null)
        {
            ContentChangeValidator.error(state.errors, path, "targetType and targetId are required.");
            return null;
        }
        Target target = new Target(input.targetType(), input.targetId());
        boolean add = input.operation() == ChangeOperation.ADD;
        Key changeKey = new Key(target, add ? null : input.fieldName());
        ContentChange previous = state.existing.get(changeKey);
        if (!validateChange(input, changeKey, previous, path, state)) return null;
        ObjectNode baseline = baseline(input, previous, target, path, state);
        if (baseline == null) return null;
        ObjectNode composed = state.effective.computeIfAbsent(target,
                t -> compose(t, baseline, state.current));
        JsonNode value = proposedValue(input, previous, composed, path, state.errors);
        if (value == null) return null;
        String reason = input.changeReason() == null && previous != null ? previous.getChangeReason()
                : ContentChangeValidator.optionalText(input.changeReason(), path + ".changeReason", state.errors);
        List<SourceCitationRequest> references = parseCitations(input.citations(), path + ".citations", state.errors);
        return new Plan(input, previous, add ? null : baseline.path(input.fieldName()), value, reason, references, path);
    }

    /**
     * Checks change against the village draft rules.
     *
     * @param input the input supplied to this operation
     * @param changeKey the change key supplied to this operation
     * @param previous the previous supplied to this operation
     * @param path the path supplied to this operation
     * @param state the state supplied to this operation
     * @return whether the stated condition holds
     */
    private boolean validateChange(VillageChangeRequest input, Key changeKey, ContentChange previous,
                                   String path, Preparation state)
    {
        if (!state.seen.add(changeKey))
        {
            ContentChangeValidator.error(state.errors, path, "Duplicate proposed change.");
            return false;
        }
        if (previous != null && previous.getOperation() != input.operation())
        {
            ContentChangeValidator.error(state.errors, path, "Operation does not match the existing change.");
            return false;
        }
        boolean add = input.operation() == ChangeOperation.ADD;
        if (add && (input.targetType() == TargetType.VILLAGE || input.fieldName() != null))
        {
            ContentChangeValidator.error(state.errors, path, "ADD supports child records only, with no fieldName.");
            return false;
        }
        if (!add && !validator.fields(input.targetType()).contains(input.fieldName()))
        {
            ContentChangeValidator.error(state.errors, path + ".fieldName", "Field is not editable for this target.");
            return false;
        }
        return true;
    }

    /**
     * Determines the published value used as the baseline for a proposed change.
     *
     * @param input the input supplied to this operation
     * @param previous the previous supplied to this operation
     * @param target the record or location addressed by the operation
     * @param path the path supplied to this operation
     * @param state the state supplied to this operation
     * @return the resulting object node
     */
    private ObjectNode baseline(VillageChangeRequest input, ContentChange previous, Target target,
                                String path, Preparation state)
    {
        if (input.operation() == ChangeOperation.ADD)
        {
            if (previous == null && targets.targetExists(input.targetType(), input.targetId()))
            {
                ContentChangeValidator.error(state.errors, path + ".targetId", "ADD target already exists.");
                return null;
            }
            return json.createObjectNode();
        }
        try
        {
            return state.baselines.computeIfAbsent(target, t -> targets.read(t.type(), t.id(), state.villageId));
        }
        catch (DraftException _)
        {
            ContentChangeValidator.error(state.errors, path + ".targetId", "Target does not belong to this village.");
            return null;
        }
    }

    /**
     * Combines baseline record fields with the proposed changes.
     *
     * @param target the record or location addressed by the operation
     * @param baseline the baseline supplied to this operation
     * @param current the current included in this operation
     * @return the resulting object node
     */
    private ObjectNode compose(Target target, ObjectNode baseline, List<ContentChange> current)
    {
        ObjectNode result = baseline.deepCopy();
        for (ContentChange old : current)
        {
            if (!key(old).target().equals(target)) continue;
            if (old.getOperation() == ChangeOperation.ADD) result.setAll((ObjectNode) json.readTree(old.getNewValue()));
            else result.set(old.getFieldName(), json.readTree(old.getNewValue()));
        }
        return result;
    }

    /**
     * Resolves the replacement value from the submitted change.
     *
     * @param input the input supplied to this operation
     * @param previous the previous supplied to this operation
     * @param composed the composed supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     * @return the resulting JSON node
     */
    private JsonNode proposedValue(VillageChangeRequest input, ContentChange previous, ObjectNode composed,
                                   String path, List<FieldViolation> errors)
    {
        boolean add = input.operation() == ChangeOperation.ADD;
        JsonNode value = input.newValue();
        if (value == null)
        {
            if (previous == null && !add)
            {
                ContentChangeValidator.error(errors, path + NEW_VALUE_PATH, "A new UPDATE requires a value.");
                return null;
            }
            value = previous == null ? json.createObjectNode() : json.readTree(previous.getNewValue());
        }
        if (add) return mergeAddition(input.targetType(), value, composed, path, errors);
        validator.validateValue(input.targetType(), input.fieldName(), value, false, path + NEW_VALUE_PATH, errors);
        checkGovernorate(input.fieldName(), value, path, errors);
        composed.set(input.fieldName(), value);
        return value;
    }

    /**
     * Applies proposed fields to a record being added by the draft.
     *
     * @param type the type supplied to this operation
     * @param value the value to convert or validate
     * @param composed the composed supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     * @return the resulting JSON node
     */
    private JsonNode mergeAddition(TargetType type, JsonNode value, ObjectNode composed,
                                   String path, List<FieldViolation> errors)
    {
        if (!value.isObject())
        {
            ContentChangeValidator.error(errors, path + NEW_VALUE_PATH, "ADD requires a partial object.");
            return null;
        }
        ObjectNode merged = composed.deepCopy();
        for (var field : value.properties())
        {
            validator.validateValue(type, field.getKey(), field.getValue(), true,
                    path + ".newValue." + field.getKey(), errors);
            merged.set(field.getKey(), field.getValue());
            checkGovernorate(field.getKey(), field.getValue(), path, errors);
        }
        composed.setAll(merged);
        return merged;
    }

    /**
     * Checks sources against the village draft rules.
     *
     * @param plans the plans included in this operation
     * @param errors the errors included in this operation
     */
    private void validateSources(List<Plan> plans, List<FieldViolation> errors)
    {
        Set<UUID> sourceIds = new HashSet<>();
        for (Plan plan : plans) plan.citations().forEach(c -> sourceIds.add(c.sourceId()));
        Set<UUID> found = new HashSet<>();
        if (!sourceIds.isEmpty()) sources.findAllById(sourceIds).forEach(s -> found.add(s.getId()));
        for (Plan plan : plans)
            for (int i = 0; i < plan.citations().size(); i++)
                if (!found.contains(plan.citations().get(i).sourceId()))
                    ContentChangeValidator.error(errors, plan.path() + ".citations[" + i + "].sourceId", "Source not found.");
    }

    /**
     * Verifies that a proposed governorate reference points to an existing district.
     *
     * @param field the field supplied to this operation
     * @param value the value to convert or validate
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     */
    private void checkGovernorate(String field, JsonNode value, String path, List<FieldViolation> errors)
    {
        if (!"governorateId".equals(field) || value == null || !value.isTextual()) return;
        try
        {
            if (!targets.governorateExists(UUID.fromString(value.asText())))
                ContentChangeValidator.error(errors, path + NEW_VALUE_PATH, "Governorate not found.");
        }
        catch (IllegalArgumentException _) { /* Type/format error is collected by the value validator. */ }
    }

    /**
     * Parses the supplied citations for use by the village draft.
     *
     * @param node the node supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     * @return the matching results in response order
     */
    private List<SourceCitationRequest> parseCitations(JsonNode node, String path, List<FieldViolation> errors)
    {
        // Omission is tracked by Plan.input().citations(); an explicit [] still replaces all references.
        if (node == null) return List.of();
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
            validateCitationFields(item, at, errors);
            UUID source = citationSource(item, at, errors);
            if (source != null)
            {
                String page = ContentChangeValidator.optionalText(item.get("pageNumber"), at + ".pageNumber", errors);
                String section = ContentChangeValidator.optionalText(item.get("sectionName"), at + ".sectionName", errors);
                String note = ContentChangeValidator.optionalText(item.get("referenceNote"), at + ".referenceNote", errors);
                SourceCitationRequest citation = new SourceCitationRequest(source, page, section, note);
                for (var violation : beanValidator.validate(citation))
                    ContentChangeValidator.error(errors, at + "." + violation.getPropertyPath(), violation.getMessage());
                if (!seen.add(List.of(source, Objects.requireNonNullElse(page, ""), Objects.requireNonNullElse(section, ""))))
                    ContentChangeValidator.error(errors, at, "Duplicate source reference.");
                result.add(citation);
            }
        }
        return result;
    }

    /**
     * Checks citation fields against the village draft rules.
     *
     * @param item the item supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     */
    private void validateCitationFields(JsonNode item, String path, List<FieldViolation> errors)
    {
        Set<String> allowed = Set.of("sourceId", "pageNumber", "sectionName", "referenceNote");
        for (var prop : item.properties())
            if (!allowed.contains(prop.getKey()))
                ContentChangeValidator.error(errors, path + "." + prop.getKey(), "Unknown field.");
    }

    /**
     * Resolves the source catalog record referenced by a proposed citation.
     *
     * @param item the item supplied to this operation
     * @param path the path supplied to this operation
     * @param errors the errors included in this operation
     * @return the identifier of the selected or created record
     */
    private UUID citationSource(JsonNode item, String path, List<FieldViolation> errors)
    {
        try
        {
            JsonNode id = item.path("sourceId");
            if (!id.isTextual()) throw new IllegalArgumentException();
            UUID source = UUID.fromString(id.asText());
            if (!source.toString().equalsIgnoreCase(id.asText())) throw new IllegalArgumentException();
            return source;
        }
        catch (IllegalArgumentException _)
        {
            ContentChangeValidator.error(errors, path + ".sourceId", "A valid source UUID is required.");
            return null;
        }
    }

    /**
     * Persists the prepared change and its associated source references.
     *
     * @param owner the editor who owns the request
     * @param root the root supplied to this operation
     * @param plan the plan supplied to this operation
     * @param current the current included in this operation
     * @param refs the refs included in this operation
     * @param correlation the correlation identifier for tracing the request
     */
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
            change = changes.save(new ContentChange(root.getId(), input.operation(), input.targetType(),
                    input.targetId(), input.fieldName(), new ContentChange.Values(
                            plan.baseline() == null ? null : plan.baseline().toString(),
                            plan.proposed().toString(), plan.reason())));
            current.add(change);
        }
        else change.revise(plan.proposed().toString(), plan.reason());
        if (input.citations() != null) replaceCitations(owner, root, change, plan.citations(), refs, correlation);
        audit.write(new AuditContext(owner, root.getVillageId(), root.getId(), correlation),
                new AuditEvent(CONTENT_REQUEST_UPDATED, "CONTENT_CHANGE", change.getId(),
                        before == null ? "CHANGE_ADDED" : "CHANGE_UPDATED"),
                before, responses.change(change, references(refs, change.getId())));
    }

    /**
     * Updates citations while preserving references that still identify the same source and locator.
     *
     * @param owner the editor who owns the request
     * @param root the root supplied to this operation
     * @param change the change supplied to this operation
     * @param proposed the proposed included in this operation
     * @param refs the refs included in this operation
     * @param correlation the correlation identifier for tracing the request
     */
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
                audit.write(new AuditContext(owner, root.getVillageId(), root.getId(), correlation),
                        new AuditEvent(CONTENT_REQUEST_UPDATED, "SOURCE_CITATION", match.getId(),
                                before == null ? "CITATION_ATTACHED" : "CITATION_UPDATED"),
                        before, responses.citation(match));
        }
        for (SourceCitation removed : old)
            if (!retained.contains(removed))
            {
                auditCitationRemoval(owner, root, removed, correlation);
                citations.deleteAll(List.of(removed));
                refs.remove(removed);
            }
    }

    /**
     * Removes a proposal that no longer changes the village baseline.
     *
     * @param owner the editor who owns the request
     * @param root the root supplied to this operation
     * @param change the change supplied to this operation
     * @param current the current included in this operation
     * @param refs the refs included in this operation
     * @param event the event supplied to this operation
     * @param correlation the correlation identifier for tracing the request
     */
    private void cancel(UUID owner, VillageContentRequest root, ContentChange change, List<ContentChange> current,
                        List<SourceCitation> refs, String event, String correlation)
    {
        var oldRefs = references(refs, change.getId());
        audit.write(new AuditContext(owner, root.getVillageId(), root.getId(), correlation),
                new AuditEvent(CONTENT_REQUEST_UPDATED, "CONTENT_CHANGE", change.getId(), event),
                responses.change(change, oldRefs), null);
        oldRefs.forEach(c -> auditCitationRemoval(owner, root, c, correlation));
        citations.deleteAll(oldRefs);
        refs.removeAll(oldRefs);
        changes.delete(change);
        current.remove(change);
    }
    /**
     * Records removal of a source reference from a draft change.
     *
     * @param owner the editor who owns the request
     * @param root the root supplied to this operation
     * @param citation the citation supplied to this operation
     * @param correlation the correlation identifier for tracing the request
     */
    private void auditCitationRemoval(UUID owner, VillageContentRequest root, SourceCitation citation, String correlation)
    {
        audit.write(new AuditContext(owner, root.getVillageId(), root.getId(), correlation),
                new AuditEvent(CONTENT_REQUEST_UPDATED, "SOURCE_CITATION", citation.getId(), "CITATION_REMOVED"),
                responses.citation(citation), null);
    }
    /**
     * Checks whether two citations identify the same source and locator.
     *
     * @param citation the citation supplied to this operation
     * @param request the request values validated before applying the operation
     * @return whether the stated condition holds
     */
    private static boolean sameReference(SourceCitation citation, SourceCitationRequest request)
    {
        return citation.getSourceId().equals(request.sourceId()) && Objects.equals(citation.getPageNumber(), request.pageNumber())
                && Objects.equals(citation.getSectionName(), request.sectionName());
    }
    /**
     * Converts the persisted citations into values for editing and comparison.
     *
     * @param refs the refs included in this operation
     * @param change the change ID
     * @return the matching results in response order
     */
    private static List<SourceCitation> references(List<SourceCitation> refs, UUID change)
    { return refs.stream().filter(c -> c.getContentChangeId().equals(change)).toList(); }
    /**
     * Identifies a proposal by its target and field within the draft.
     *
     * @param c the c supplied to this operation
     * @return the resulting key
     */
    private static Key key(ContentChange c)
    { return new Key(new Target(c.getTargetType(), c.getTargetRecordId()), c.getFieldName()); }
    /**
     * Checks whether two JSON values represent the same proposed content.
     *
     * @param left the left supplied to this operation
     * @param right the right supplied to this operation
     * @return whether the stated condition holds
     */
    static boolean equalValue(JsonNode left, JsonNode right)
    {
        if (left.isNumber() && right.isNumber()) return left.decimalValue().compareTo(right.decimalValue()) == 0;
        return left.equals(right);
    }
}
