package ps.qaryati.api.editor.villagedraft.application;

import jakarta.persistence.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.editor.villagedraft.domain.TargetType;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.*;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VillageTargetReaderTest
{
    private final VillageRepository villages = mock(VillageRepository.class);
    private final VillageNameRepository names = mock(VillageNameRepository.class);
    private final EntityManager entities = mock(EntityManager.class);
    private final VillageTargetReader reader = new VillageTargetReader(villages, names,
            mock(PopulationRecordRepository.class), mock(HistoricalEventRepository.class),
            mock(LandmarkRepository.class), mock(HeritageItemRepository.class),
            mock(EconomicActivityRepository.class), mock(PublicFacilityRepository.class),
            JsonMapper.builder().build(), new ContentChangeValidator(), entities);

    @Test void locksVillageAndRequiresPublishedStatus()
    {
        UUID id = UUID.randomUUID();
        Village v = BeanUtils.instantiateClass(Village.class);
        ReflectionTestUtils.setField(v, "status", "PUBLISHED");
        when(villages.findById(id)).thenReturn(Optional.of(v));
        assertSame(v, reader.requireEditableVillage(id));
        verify(entities).lock(v, LockModeType.PESSIMISTIC_READ);
        verify(entities).refresh(v);
        ReflectionTestUtils.setField(v, "status", "ARCHIVED");
        assertEquals(409, assertThrows(DraftException.class, () -> reader.requireEditableVillage(id)).getStatus().value());
    }
    @Test void scopesChildLookupToVillage()
    {
        UUID id = UUID.randomUUID(), village = UUID.randomUUID();
        assertEquals(404, assertThrows(DraftException.class,
                () -> reader.read(TargetType.VILLAGE_NAME, id, village)).getStatus().value());
        verify(names).findByIdAndVillageId(id, village);
    }
    @Test void returnsOnlyAllowlistedBusinessFields()
    {
        UUID id = UUID.randomUUID();
        Village v = BeanUtils.instantiateClass(Village.class);
        ReflectionTestUtils.setField(v, "historicalOverview", "History");
        ReflectionTestUtils.setField(v, "status", "PUBLISHED");
        when(villages.findById(id)).thenReturn(Optional.of(v));
        var tree = reader.read(TargetType.VILLAGE, id, id);
        assertEquals("History", tree.path("historicalOverview").asText());
        assertFalse(tree.has("status"));
        assertFalse(tree.has("id"));
        assertFalse(tree.has("createdAt"));
    }
}
