package ps.qaryati.api.geography.village.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VillageQueryServiceTest {

    @Mock
    private VillageRepository villageRepository;

    @InjectMocks
    private VillageQueryService villageQueryService;

    private Village village;

    @BeforeEach
    void setUp() throws Exception {
        Constructor<Village> constructor =
                Village.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        village = constructor.newInstance();

        ReflectionTestUtils.setField(village, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(village, "governorateId", UUID.randomUUID());
        ReflectionTestUtils.setField(village, "arabicName", "بيتا");
        ReflectionTestUtils.setField(village, "englishName", "Beita");
        ReflectionTestUtils.setField(village, "status", "PUBLISHED");
    }

    @Test
    void shouldReturnPublishedVillages() {
        when(villageRepository.findAllByStatusOrderByEnglishNameAsc("PUBLISHED"))
                .thenReturn(List.of(village));

        List<VillageSummaryResponse> result =
                villageQueryService.listPublishedVillages();

        assertEquals(1, result.size());
        assertEquals("بيتا", result.get(0).arabicName());
        assertEquals("Beita", result.get(0).englishName());
        assertEquals(village.getId(), result.get(0).id());
        assertEquals(village.getGovernorateId(), result.get(0).governorateId());

        verify(villageRepository)
                .findAllByStatusOrderByEnglishNameAsc("PUBLISHED");
    }

    @Test
    void shouldReturnEmptyListWhenNoPublishedVillagesExist() {
        when(villageRepository.findAllByStatusOrderByEnglishNameAsc("PUBLISHED"))
                .thenReturn(List.of());

        List<VillageSummaryResponse> result =
                villageQueryService.listPublishedVillages();

        assertEquals(0, result.size());

        verify(villageRepository)
                .findAllByStatusOrderByEnglishNameAsc("PUBLISHED");
    }
}