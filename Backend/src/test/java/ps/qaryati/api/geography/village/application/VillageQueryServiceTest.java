package ps.qaryati.api.geography.village.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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

        ReflectionTestUtils.setField(
                village, "id", UUID.randomUUID()
        );

        ReflectionTestUtils.setField(
                village, "governorateId", UUID.randomUUID()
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
    // EXISTING TEST 1: Get all published villages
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

    // =====================================================
    // EXISTING TEST 2: Empty village list
    // =====================================================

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

    // =====================================================
    // NEW TEST 3: Get published village details by ID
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

    // =====================================================
    // NEW TEST 4: Village does not exist
    // =====================================================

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

    // =====================================================
    // NEW TEST 5: Village is not published
    // =====================================================

    @Test
    void shouldReturnNotFoundWhenVillageIsNotPublished() {

        UUID villageId = village.getId();

        ReflectionTestUtils.setField(
                village, "status", "DRAFT"
        );

        // The repository must not return unpublished villages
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
}