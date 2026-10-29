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
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;
import ps.qaryati.api.geography.village.infrastructure.VillageRepository;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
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

        ReflectionTestUtils.setField(
                village, "id", UUID.randomUUID()
        );

        ReflectionTestUtils.setField(
                village, "governorateId", governorateId
        );

        ReflectionTestUtils.setField(
                village, "arabicName", "بيتا"
        );

        ReflectionTestUtils.setField(
                village, "englishName", "Beita"
        );

        ReflectionTestUtils.setField(
                village, "status", "PUBLISHED"
        );

        ReflectionTestUtils.setField(
                village, "latitude", new BigDecimal("32.000000")
        );

        ReflectionTestUtils.setField(
                village, "longitude", new BigDecimal("35.000000")
        );

        ReflectionTestUtils.setField(
                village, "nameOrigin", "Village name origin"
        );

        ReflectionTestUtils.setField(
                village, "locationDescription", "Near Nablus"
        );

        ReflectionTestUtils.setField(
                village, "elevationMeters", new BigDecimal("500.00")
        );

        ReflectionTestUtils.setField(
                village, "landAreaDunams", new BigDecimal("10000.00")
        );

        ReflectionTestUtils.setField(
                village, "historicalOverview", "Historical information"
        );

        ReflectionTestUtils.setField(
                village, "localAuthorityName", "Beita Municipality"
        );

        ReflectionTestUtils.setField(
                village, "localAuthorityType", "MUNICIPALITY"
        );
    }

    // =====================================================
    // EXISTING TESTS — PUBLISHED VILLAGES
    // =====================================================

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

    // =====================================================
    // PR #10 — VILLAGE DETAILS
    // =====================================================

    @Test
    void shouldReturnPublishedVillageDetailsById() {

        UUID villageId = village.getId();

        when(villageRepository.findByIdAndStatus(villageId, "PUBLISHED"))
                .thenReturn(Optional.of(village));

        VillageDetailsResponse result =
                villageQueryService.getPublishedVillageById(villageId);

        assertEquals(villageId, result.id());
        assertEquals(village.getGovernorateId(), result.governorateId());
        assertEquals("بيتا", result.arabicName());
        assertEquals("Beita", result.englishName());

        assertEquals(new BigDecimal("32.000000"), result.latitude());
        assertEquals(new BigDecimal("35.000000"), result.longitude());

        assertEquals("Village name origin", result.nameOrigin());
        assertEquals("Near Nablus", result.locationDescription());

        assertEquals(new BigDecimal("500.00"), result.elevationMeters());
        assertEquals(new BigDecimal("10000.00"), result.landAreaDunams());

        assertEquals("Historical information", result.historicalOverview());
        assertEquals("Beita Municipality", result.localAuthorityName());
        assertEquals("MUNICIPALITY", result.localAuthorityType());

        verify(villageRepository)
                .findByIdAndStatus(villageId, "PUBLISHED");
    }

    @Test
    void shouldReturnNotFoundWhenVillageDoesNotExist() {

        UUID villageId = UUID.randomUUID();

        when(villageRepository.findByIdAndStatus(villageId, "PUBLISHED"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> villageQueryService.getPublishedVillageById(villageId)
                );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(villageRepository)
                .findByIdAndStatus(villageId, "PUBLISHED");
    }

    @Test
    void shouldReturnNotFoundWhenVillageIsNotPublished() {

        UUID villageId = village.getId();

        ReflectionTestUtils.setField(
                village, "status", "DRAFT"
        );

        when(villageRepository.findByIdAndStatus(villageId, "PUBLISHED"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> villageQueryService.getPublishedVillageById(villageId)
                );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(villageRepository)
                .findByIdAndStatus(villageId, "PUBLISHED");
    }

    // =====================================================
    // PR #8 — SEARCH AND FILTER
    // =====================================================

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

    // =====================================================
    // PR #8 — SEARCH INPUT HANDLING
    // =====================================================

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

    // =====================================================
    // PR #8 — PAGINATION AND SORTING
    // =====================================================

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