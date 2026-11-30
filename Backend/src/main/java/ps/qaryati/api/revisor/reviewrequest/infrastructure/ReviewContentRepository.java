package ps.qaryati.api.revisor.reviewrequest.infrastructure;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import lombok.RequiredArgsConstructor;
import org.hibernate.Session;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.editor.villagedraft.application.ContentChangeValidator;
import ps.qaryati.api.editor.villagedraft.domain.ChangeOperation;
import ps.qaryati.api.editor.villagedraft.domain.TargetType;
import ps.qaryati.api.visitor.geography.village.domain.*;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleException;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictStatus;
import ps.qaryati.api.revisor.reviewrequest.domain.ReviewConflict;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.shared.domain.BaseEntity;
import ps.qaryati.api.shared.error.FieldViolation;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Applies whitelisted snapshot fields to their mapped catalog entities. */
@Repository
@RequiredArgsConstructor
public class ReviewContentRepository
{
    private final EntityManager entities;
    private final ObjectMapper json;
    private final ContentChangeValidator validator;

    /**
     * Finds any recorded unresolved conflict containing a submitted change.
     *
     * @param changeIds the changes included in the reviewed snapshot
     * @return whether a conflict still requires a decision
     */
    public boolean hasUnresolvedConflict(Collection<UUID> changeIds)
    {
        if (changeIds.isEmpty()) return false;
        var builder = entities.getCriteriaBuilder();
        var query = builder.createQuery(UUID.class);
        var conflicts = query.from(ReviewConflict.class);
        query.select(conflicts.get("id"))
                .where(conflicts.get("status").in(ConflictStatus.POTENTIAL, ConflictStatus.CONFIRMED),
                        conflicts.joinSet("changeIds").in(changeIds));
        return !entities.createQuery(query).setMaxResults(1).getResultList().isEmpty();
    }

    /**
     * Groups reviewed fields by their target so related fields update together.
     *
     * @param villageId the locked village that owns the content
     * @param changes the verified snapshot changes
     * @param when the shared publication timestamp
     */
    public void apply(UUID villageId, List<ContentChangeSnapshot> changes, Instant when)
    {
        Map<Target, List<ContentChangeSnapshot>> targets = new LinkedHashMap<>();
        for (var change : changes)
        {
            if (change.targetRecordId() == null) throw ReviewCycleException.contentConflict();
            var target = new Target(TargetType.valueOf(change.targetType()), change.targetRecordId());
            targets.computeIfAbsent(target, ignored -> new ArrayList<>()).add(change);
        }
        targets.forEach((target, entries) -> applyTarget(villageId, target, entries, when));
    }

    /**
     * Validates and writes a single approved field on an already locked village.
     *
     * @param village the village locked by the decision transaction
     * @param field the field selected by the correction
     * @param value the approved value, converted to its JSON type
     * @param when the time of the decision
     */
    public void applyVillageField(Village village, String field, JsonNode value, Instant when)
    {
        ObjectNode current = json.valueToTree(village);
        ObjectNode proposed = json.createObjectNode();
        proposed.set(field, value);
        validate(TargetType.VILLAGE, proposed, current.setAll(proposed), false);
        update(Village.class, village.getId(), proposed, when);
        entities.refresh(village);
    }

    /**
     * Applies one addition or one set of updates to an entity in the reviewed village.
     *
     * @param villageId the village that owns the record
     * @param target the mapped target type and ID
     * @param changes all snapshot changes for the record
     * @param when the publication timestamp
     */
    private void applyTarget(UUID villageId, Target target, List<ContentChangeSnapshot> changes, Instant when)
    {
        Class<? extends BaseEntity> type = entityClass(target.type());
        if (ChangeOperation.ADD.name().equals(changes.getFirst().operation()))
        {
            if (changes.size() != 1 || target.type() == TargetType.VILLAGE
                    || changes.getFirst().fieldName() != null || entities.find(type, target.id()) != null
                    || !(changes.getFirst().newValue() instanceof ObjectNode proposed))
                throw ReviewCycleException.contentConflict();
            insert(type, target, villageId, proposed, when);
            return;
        }

        BaseEntity catalogEntry = entities.find(type, target.id(), LockModeType.PESSIMISTIC_WRITE);
        if (catalogEntry == null) throw ReviewCycleException.contentConflict();
        ObjectNode current = json.valueToTree(catalogEntry);
        if (target.type() == TargetType.VILLAGE
                ? !target.id().equals(villageId) : !villageId.toString().equals(current.path("villageId").asString()))
            throw ReviewCycleException.contentConflict();
        var proposed = fieldsToUpdate(target, current, changes);
        update(type, target.id(), proposed, when);
    }

    /**
     * Checks that the current values still match the reviewed baseline.
     *
     * @param target the scope and field policy of the target
     * @param current the locked catalog record
     * @param changes the snapshot updates for the record
     * @return only the fields that were approved for this target
     */
    private ObjectNode fieldsToUpdate(Target target, ObjectNode current, List<ContentChangeSnapshot> changes)
    {
        ObjectNode updates = json.createObjectNode();
        for (var change : changes)
        {
            String field = change.fieldName();
            if (!ChangeOperation.UPDATE.name().equals(change.operation()) || field == null || updates.has(field)
                    || !sameValue(current.get(field), change.oldValue()))
                throw ReviewCycleException.contentConflict();
            updates.set(field, change.newValue());
        }
        validate(target.type(), updates, current.deepCopy().setAll(updates), false);
        return updates;
    }

    /**
     * Compares stored and snapshot values independent of numeric scale or JSON number representation.
     *
     * @param current the current catalog value
     * @param baseline the value frozen at submission
     * @return whether the values represent the same content
     */
    private static boolean sameValue(JsonNode current, JsonNode baseline)
    {
        if (current == null || current.isNull()) return baseline == null || baseline.isNull();
        if (current.isNumber() && baseline != null && baseline.isNumber())
            return current.decimalValue().compareTo(baseline.decimalValue()) == 0;
        return Objects.equals(current, baseline);
    }

    /**
     * Checks the editable fields and the effective record formed by the changes.
     *
     * @param type the policy for the target's permitted fields
     * @param changes reviewed values to be written
     * @param effective the resulting catalog record
     * @param addition whether the operation creates a child record
     */
    private void validate(TargetType type, ObjectNode changes, ObjectNode effective, boolean addition)
    {
        List<FieldViolation> errors = new ArrayList<>();
        changes.properties().forEach(field ->
                validator.validateValue(type, field.getKey(), field.getValue(), addition, field.getKey(), errors));
        validator.validateEffective(effective, "changes", errors);
        if (!errors.isEmpty()) throw ReviewCycleException.contentConflict();
    }

    /**
     * Writes a child record with the exact ID reserved by the editor's submission.
     *
     * @param type the JPA entity class
     * @param target the target type and reserved record ID
     * @param villageId the owning village
     * @param proposed the validated snapshot fields
     * @param when the publication timestamp
     */
    private <T extends BaseEntity> void insert(Class<T> type, Target target, UUID villageId,
                                               ObjectNode proposed, Instant when)
    {
        validate(target.type(), proposed, proposed, true);
        Session session = entities.unwrap(Session.class);
        var builder = session.getCriteriaBuilder();
        var insertion = builder.createCriteriaInsertValues(type);
        var root = insertion.getTarget();
        var fields = new ArrayList<Path<?>>();
        var values = new ArrayList<Expression<?>>();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", target.id());
        row.put("villageId", villageId);
        row.put("createdAt", when);
        row.put("updatedAt", when);
        proposed.properties().forEach(field -> {
            if (!field.getValue().isNull())
                row.put(field.getKey(), typedValue(type, field.getKey(), field.getValue()));
        });
        row.forEach((name, value) -> {
            fields.add(root.get(name));
            values.add(builder.literal(value));
        });
        insertion.setInsertionTargetPaths(fields);
        insertion.values(builder.values(values));
        session.createMutationQuery(insertion).executeUpdate();
    }

    /**
     * Updates the approved fields without replacing unrelated catalog data.
     *
     * @param type the JPA entity class
     * @param id the previously locked record ID
     * @param proposed the fields and values to update together
     * @param when the publication timestamp
     */
    private <T extends BaseEntity> void update(Class<T> type, UUID id, ObjectNode proposed, Instant when)
    {
        var builder = entities.getCriteriaBuilder();
        var update = builder.createCriteriaUpdate(type);
        var root = update.from(type);
        proposed.properties().forEach(field ->
                update.set(root.get(field.getKey()), typedValue(type, field.getKey(), field.getValue())));
        update.set(root.get("updatedAt"), when).where(builder.equal(root.get("id"), id));
        if (entities.createQuery(update).executeUpdate() != 1) throw ReviewCycleException.contentConflict();
    }

    /**
     * Converts reviewed JSON to the type of the mapped field.
     *
     * @param type the entity being updated
     * @param field a field permitted by the content validator
     * @param value its reviewed JSON value
     * @return the corresponding typed database value
     */
    private Object typedValue(Class<?> type, String field, JsonNode value)
    {
        Class<?> javaType = entities.getMetamodel().entity(type).getAttribute(field).getJavaType();
        return json.treeToValue(value, javaType);
    }

    /**
     * Maps supported editor targets to their catalog entity types.
     *
     * @param type the validated content target
     * @return its mapped catalog entity type
     */
    private static Class<? extends BaseEntity> entityClass(TargetType type)
    {
        return switch (type)
        {
            case VILLAGE -> Village.class;
            case VILLAGE_NAME -> VillageName.class;
            case POPULATION_RECORD -> PopulationRecord.class;
            case HISTORICAL_EVENT -> HistoricalEvent.class;
            case LANDMARK -> Landmark.class;
            case HERITAGE_ITEM -> HeritageItem.class;
            case ECONOMIC_ACTIVITY -> EconomicActivity.class;
            case PUBLIC_FACILITY -> PublicFacility.class;
        };
    }

    /**
     * Identifies a single catalog record within the approved snapshot.
     *
     * @param type the mapped editor target type
     * @param id the target record ID
     */
    private record Target(TargetType type, UUID id) {}
}
