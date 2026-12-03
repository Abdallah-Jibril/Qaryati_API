package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ps.qaryati.api.editor.villagedraft.domain.TargetType;
import ps.qaryati.api.editor.villagedraft.api.dto.VillageDraftContext;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.*;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Reads published baseline values used to validate draft edits. */
@Component
@RequiredArgsConstructor
public class VillageTargetReader
{
    private static final String VILLAGE_NOT_EDITABLE = "QRY-EDT-VILLAGE-NOT-EDITABLE";
    private final VillageRepository villages;
    private final VillageNameRepository names;
    private final PopulationRecordRepository populations;
    private final HistoricalEventRepository events;
    private final LandmarkRepository landmarks;
    private final HeritageItemRepository heritage;
    private final EconomicActivityRepository economic;
    private final PublicFacilityRepository facilities;
    private final ObjectMapper mapper;
    private final ContentChangeValidator validator;
    private final EntityManager entityManager;

    /**
     * Requires editable village before continuing the village target reader operation.
     *
     * @param id the identifier of the requested record
     * @return the resulting village
     */
    public Village requireEditableVillage(UUID id)
    {
        Village village = villages.findById(id).orElseThrow(DraftException::notFound);
        // A shared row lock prevents archive/publication changes during the draft transaction.
        entityManager.lock(village, jakarta.persistence.LockModeType.PESSIMISTIC_READ);
        entityManager.refresh(village);
        if (!"PUBLISHED".equals(village.getStatus()))
            throw DraftException.conflict(VILLAGE_NOT_EDITABLE);
        return village;
    }

    /** Locks and reloads the village before confirming that the assigned target can be edited. */
    public Village requireAssignedDraftVillage(UUID id)
    {
        Village village = villages.findById(id).orElseThrow(DraftException::notFound);
        entityManager.lock(village, jakarta.persistence.LockModeType.PESSIMISTIC_READ);
        entityManager.refresh(village);
        if (!"DRAFT".equals(village.getStatus()))
            throw DraftException.conflict(VILLAGE_NOT_EDITABLE);
        return village;
    }

    /** Requires a draft-status village when reading an assigned new-village request. */
    public Village requireAssignedDraftVillageForRead(UUID id)
    {
        Village village = villages.findById(id).orElseThrow(DraftException::notFound);
        if (!"DRAFT".equals(village.getStatus()))
            throw DraftException.conflict(VILLAGE_NOT_EDITABLE);
        return village;
    }

    /** Reads basic context for a previously authorized draft. */
    public VillageDraftContext draftVillageContext(UUID id)
    {
        return villages.findById(id).map(VillageDraftContext::from).orElse(null);
    }

    /** Reads the villages for one authorized draft page in a single query. */
    public Map<UUID, VillageDraftContext> draftVillageContexts(List<VillageContentRequest> requests)
    {
        if (requests.isEmpty()) return Map.of();
        List<UUID> ids = requests.stream().map(VillageContentRequest::getVillageId).distinct().toList();
        return villages.findAllByIdIn(ids).stream()
                .collect(Collectors.toMap(Village::getId, VillageDraftContext::from));
    }

    /**
     * Reads the published baseline for the target of a proposed change.
     *
     * @param type the type supplied to this operation
     * @param id the identifier of the requested record
     * @param villageId the village ID
     * @return the resulting object node
     */
    public ObjectNode read(TargetType type, UUID id, UUID villageId)
    {
        Object entity = switch (type)
        {
            case VILLAGE -> id.equals(villageId) ? villages.findById(id).orElse(null) : null;
            case VILLAGE_NAME -> names.findByIdAndVillageId(id, villageId).orElse(null);
            case POPULATION_RECORD -> populations.findByIdAndVillageId(id, villageId).orElse(null);
            case HISTORICAL_EVENT -> events.findByIdAndVillageId(id, villageId).orElse(null);
            case LANDMARK -> landmarks.findByIdAndVillageId(id, villageId).orElse(null);
            case HERITAGE_ITEM -> heritage.findByIdAndVillageId(id, villageId).orElse(null);
            case ECONOMIC_ACTIVITY -> economic.findByIdAndVillageId(id, villageId).orElse(null);
            case PUBLIC_FACILITY -> facilities.findByIdAndVillageId(id, villageId).orElse(null);
        };
        if (entity == null) throw DraftException.notFound();
        JsonNode tree = mapper.valueToTree(entity);
        ObjectNode content = mapper.createObjectNode();
        for (String field : validator.fields(type)) content.set(field, tree.path(field));
        return content;
    }

    /**
     * Checks whether the addressed record belongs to the village.
     *
     * @param type the type supplied to this operation
     * @param id the identifier of the requested record
     * @return whether the stated condition holds
     */
    public boolean targetExists(TargetType type, UUID id)
    {
        Class<?> entity = switch (type)
        {
            case VILLAGE -> ps.qaryati.api.visitor.geography.village.domain.Village.class;
            case VILLAGE_NAME -> ps.qaryati.api.visitor.geography.village.domain.VillageName.class;
            case POPULATION_RECORD -> ps.qaryati.api.visitor.geography.village.domain.PopulationRecord.class;
            case HISTORICAL_EVENT -> ps.qaryati.api.visitor.geography.village.domain.HistoricalEvent.class;
            case LANDMARK -> ps.qaryati.api.visitor.geography.village.domain.Landmark.class;
            case HERITAGE_ITEM -> ps.qaryati.api.visitor.geography.village.domain.HeritageItem.class;
            case ECONOMIC_ACTIVITY -> ps.qaryati.api.visitor.geography.village.domain.EconomicActivity.class;
            case PUBLIC_FACILITY -> ps.qaryati.api.visitor.geography.village.domain.PublicFacility.class;
        };
        return entityManager.find(entity, id) != null;
    }

    /**
     * Checks whether the supplied governorate ID exists.
     *
     * @param id the identifier of the requested record
     * @return whether the stated condition holds
     */
    public boolean governorateExists(UUID id)
    {
        return entityManager.find(ps.qaryati.api.visitor.geography.governorate.domain.Governorate.class, id) != null;
    }
}
