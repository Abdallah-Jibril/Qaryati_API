package ps.qaryati.api.geography.village.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.lang.reflect.Constructor;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VillageQueryServiceTest {

    @Mock
    private VillageRepository villageRepository;

    @InjectMocks
    private VillageQueryService villageQueryService;

    private Village village;
    private UUID governorateId;

    @BeforeEach
    void setUp() throws Exception {
        Constructor<Village> constructor =
                Village.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        village = constructor.newInstance();

        governorateId = UUID.randomUUID();

        ReflectionTestUtils.setField(village, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(village, "governorateId", governorateId);
        ReflectionTestUtils.setField(village, "arabicName", "بيتا");
        ReflectionTestUtils.setField(village, "englishName", "Beita");
        ReflectionTestUtils.setField(village, "status", "PUBLISHED");
    }

    // =========================================================
    // Existing tests
    // =========================================================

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

        assertTrue(result.isEmpty());

        verify(villageRepository)
                .findAllByStatusOrderByEnglishNameAsc("PUBLISHED");
    }

    // =========================================================
    // Search and pagination tests
    // =========================================================

    @Test
    void shouldSearchPublishedVillagesByEnglishName() {
        Page<Village> villagePage =
                new PageImpl<>(List.of(village));

        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("Beita"),
                any(Pageable.class)
        )).thenReturn(villagePage);

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(
                        "Beita", null, 0, 10
                );

        assertEquals(1, result.getTotalElements());
        assertEquals("Beita", result.getContent().get(0).englishName());

        verify(villageRepository).searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("Beita"),
                any(Pageable.class)
        );
    }

    @Test
    void shouldSearchPublishedVillagesByArabicName() {
        Page<Village> villagePage =
                new PageImpl<>(List.of(village));

        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("بيتا"),
                any(Pageable.class)
        )).thenReturn(villagePage);

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(
                        "بيتا", null, 0, 10
                );

        assertEquals(1, result.getTotalElements());
        assertEquals("بيتا", result.getContent().get(0).arabicName());

        verify(villageRepository).searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("بيتا"),
                any(Pageable.class)
        );
    }

    @Test
    void shouldFilterPublishedVillagesByGovernorate() {
        Page<Village> villagePage =
                new PageImpl<>(List.of(village));

        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                eq(governorateId),
                eq(""),
                any(Pageable.class)
        )).thenReturn(villagePage);

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(
                        null, governorateId, 0, 10
                );

        assertEquals(1, result.getTotalElements());
        assertEquals(
                governorateId,
                result.getContent().get(0).governorateId()
        );

        verify(villageRepository).searchPublishedVillages(
                eq("PUBLISHED"),
                eq(governorateId),
                eq(""),
                any(Pageable.class)
        );
    }

    @Test
    void shouldSupportCombinedSearchAndGovernorateFilter() {
        Page<Village> villagePage =
                new PageImpl<>(List.of(village));

        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                eq(governorateId),
                eq("Beita"),
                any(Pageable.class)
        )).thenReturn(villagePage);

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(
                        "Beita", governorateId, 0, 10
                );

        assertEquals(1, result.getTotalElements());

        verify(villageRepository).searchPublishedVillages(
                eq("PUBLISHED"),
                eq(governorateId),
                eq("Beita"),
                any(Pageable.class)
        );
    }

    @Test
    void shouldTrimSearchName() {
        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("Beita"),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        villageQueryService.searchPublishedVillages(
                "  Beita  ", null, 0, 10
        );

        verify(villageRepository).searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("Beita"),
                any(Pageable.class)
        );
    }

    @Test
    void shouldTreatBlankNameAsNoFilter() {
        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq(""),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        villageQueryService.searchPublishedVillages(
                "   ", null, 0, 10
        );

        verify(villageRepository).searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq(""),
                any(Pageable.class)
        );
    }

    @Test
    void shouldReturnEmptyPageWhenNoVillagesMatch() {
        when(villageRepository.searchPublishedVillages(
                eq("PUBLISHED"),
                isNull(),
                eq("Unknown"),
                any(Pageable.class)
        )).thenReturn(Page.empty());

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(
                        "Unknown", null, 0, 10
                );

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    void shouldApplyPaginationAndStableSorting() {
        PageRequest expectedPageRequest = PageRequest.of(
                1,
                5,
                Sort.by(
                        Sort.Order.asc("englishName"),
                        Sort.Order.asc("id")
                )
        );

        Page<Village> villagePage = new PageImpl<>(
                List.of(village),
                expectedPageRequest,
                12
        );

        when(villageRepository.searchPublishedVillages(
                "PUBLISHED",
                null,
                "",
                expectedPageRequest
        )).thenReturn(villagePage);

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(
                        null, null, 1, 5
                );

        assertEquals(1, result.getNumber());
        assertEquals(5, result.getSize());
        assertEquals(12, result.getTotalElements());
        assertEquals(3, result.getTotalPages());

        verify(villageRepository).searchPublishedVillages(
                "PUBLISHED",
                null,
                "",
                expectedPageRequest
        );
    }
}