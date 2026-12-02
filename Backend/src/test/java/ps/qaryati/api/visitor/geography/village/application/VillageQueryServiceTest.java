package ps.qaryati.api.visitor.geography.village.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository;
import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository.PublishedVillageRevision;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageNameRepository;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VillageQueryServiceTest {

    @Mock
    private VillageRepository villageRepository;

    @Mock
    private VillageNameRepository villageNames;

    @Mock
    private PublicGeographyRevisionRepository revisions;

    @Mock
    private VillageHighlightsReader highlights;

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
        assertEquals(village.getLatitude(), result.get(0).latitude());
        assertEquals(village.getLongitude(), result.get(0).longitude());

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
        var profile = new VillageHighlights(List.of(), List.of(), List.of(),
                List.of(new VillageHighlights.Item("مدرسة", "Village School", "SCHOOL", "Public school")), List.of());

        when(revisions.findPublishedVillageRevision(villageId))
                .thenReturn(Optional.of(new PublishedVillageRevision(villageId, "current village revision")));
        when(villageRepository.findByIdAndStatus(villageId, "PUBLISHED"))
                .thenReturn(Optional.of(village));

        when(highlights.read(villageId)).thenReturn(profile);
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
        assertEquals(profile, result.highlights());

        assertSame(result, villageQueryService.getPublishedVillageById(villageId));
        verify(revisions, times(2)).findPublishedVillageRevision(villageId);
        verify(highlights).read(villageId);
        verify(villageRepository)
                .findByIdAndStatus(villageId, "PUBLISHED");
    }

    @Test
    void shouldReturnNotFoundWhenVillageDoesNotExist() {

        UUID villageId = UUID.randomUUID();

        when(revisions.findPublishedVillageRevision(villageId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> villageQueryService.getPublishedVillageById(villageId)
                );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(revisions).findPublishedVillageRevision(villageId);
    }

    @Test
    void shouldReturnNotFoundWhenVillageIsNotPublished() {

        UUID villageId = village.getId();

        ReflectionTestUtils.setField(
                village, "status", "DRAFT"
        );

        when(revisions.findPublishedVillageRevision(villageId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> villageQueryService.getPublishedVillageById(villageId)
                );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());

        verify(revisions).findPublishedVillageRevision(villageId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Beita", "بيتا", "  BÉITA  "})
    void searchesByEitherPrimaryName(String query) {
        VillageSummaryResponse summary = VillageMapper.toSummary(village);
        when(villageRepository.findSummariesByStatus("PUBLISHED")).thenReturn(List.of(summary));

        Page<VillageSummaryResponse> result = villageQueryService.searchPublishedVillages(query, null, 0, 10);

        assertEquals(List.of(summary), result.getContent());
        verify(villageNames).findSearchNamesByVillageIdIn(List.of(summary.id()));
        verifyNoInteractions(revisions);
    }

    @Test
    void filtersNameSearchCandidatesByGovernorate() {
        VillageSummaryResponse summary = VillageMapper.toSummary(village);
        when(villageRepository.findSummariesByStatusAndGovernorateId("PUBLISHED", governorateId))
                .thenReturn(List.of(summary));

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages("Beita", governorateId, 0, 10);

        assertEquals(List.of(summary), result.getContent());
        verify(villageNames).findSearchNamesByVillageIdIn(List.of(summary.id()));
    }

    @Test
    void browsesPublishedVillagesWithinTheSelectedGovernorate() {
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("englishName", "id"));
        when(villageRepository.findAllByStatusAndGovernorateId("PUBLISHED", governorateId, pageable))
                .thenReturn(new PageImpl<>(List.of(village), pageable, 1));

        Page<VillageSummaryResponse> result =
                villageQueryService.searchPublishedVillages(null, governorateId, 0, 10);

        assertEquals(governorateId, result.getContent().getFirst().governorateId());
        verifyNoInteractions(villageNames, revisions);
    }

    @Test
    void treatsBlankNamesAsAnAlphabeticalCatalogRequest() {
        PageRequest pageable = PageRequest.of(1, 5, Sort.by("englishName", "id"));
        when(villageRepository.findAllByStatus("PUBLISHED", pageable))
                .thenReturn(new PageImpl<>(List.of(village), pageable, 12));

        Page<VillageSummaryResponse> result = villageQueryService.searchPublishedVillages("   ", null, 1, 5);

        assertEquals(1, result.getNumber());
        assertEquals(5, result.getSize());
        assertEquals(12, result.getTotalElements());
        verifyNoInteractions(revisions);
        assertEquals(3, result.getTotalPages());
        verifyNoInteractions(villageNames);
    }

    @Test
    void reusesTheDefaultUnfilteredPageWhileTheRevisionMatches() {
        String published = Village.AdministrativeStatus.PUBLISHED.name();
        PageRequest pageable = PageRequest.of(0, 10, Sort.by("englishName", "id"));
        when(revisions.publishedVillagePageRevision(10)).thenReturn("current published page revision");
        when(villageRepository.findAllByStatus(published, pageable))
                .thenReturn(new PageImpl<>(List.of(village), pageable, 1));

        Page<VillageSummaryResponse> firstResponse = villageQueryService.searchPublishedVillages(null, null, 0, 10);
        Page<VillageSummaryResponse> repeatedResponse = villageQueryService.searchPublishedVillages("  ", null, 0, 10);

        assertEquals(List.of(VillageMapper.toSummary(village)), firstResponse.getContent());
        assertSame(firstResponse, repeatedResponse);
        verify(revisions, times(2)).publishedVillagePageRevision(10);
        verify(villageRepository).findAllByStatus(published, pageable);
    }

    @Test
    void returnsAnEmptyPageWithoutLookingUpNamesForSymbolOnlyQueries() {
        assertTrue(villageQueryService.searchPublishedVillages("%_!", null, 0, 10).isEmpty());
        verifyNoInteractions(villageRepository, villageNames);
    }

    @Test
    void skipsTheAliasQueryWhenNoPublishedCandidatesExist() {
        when(villageRepository.findSummariesByStatusAndGovernorateId("PUBLISHED", governorateId))
                .thenReturn(List.of());

        assertTrue(villageQueryService.searchPublishedVillages("Beita", governorateId, 0, 10).isEmpty());
        verifyNoInteractions(villageNames);
    }

    @Test
    void returnsAnEmptyPageWhenNoneOfThePublishedNamesMatch() {
        when(villageRepository.findSummariesByStatus("PUBLISHED"))
                .thenReturn(List.of(VillageMapper.toSummary(village)));

        Page<VillageSummaryResponse> result = villageQueryService.searchPublishedVillages("Unknown", null, 0, 10);

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }
}
