package ps.qaryati.api.geography.village.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VillageControllerTest {

    @Mock
    private VillageQueryService villageQueryService;

    @InjectMocks
    private VillageController villageController;

    private VillageSummaryResponse village;
    private UUID governorateId;

    @BeforeEach
    void setUp() {

        governorateId = UUID.randomUUID();

        village = new VillageSummaryResponse(
                UUID.randomUUID(),
                "بيتا",
                "Beita",
                governorateId
        );
    }

    @Test
    void shouldReturnPublishedVillagesWithOkStatus() {

        Page<VillageSummaryResponse> villages =
                new PageImpl<>(
                        List.of(village),
                        PageRequest.of(0, 10),
                        1
                );

        when(villageQueryService.searchPublishedVillages(
                null, null, 0, 10
        )).thenReturn(villages);

        ResponseEntity<Page<VillageSummaryResponse>> response =
                villageController.listPublishedVillages(
                        null, null, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getTotalElements());
        assertEquals(village, response.getBody().getContent().get(0));

        verify(villageQueryService)
                .searchPublishedVillages(null, null, 0, 10);
    }

    @Test
    void shouldReturnEmptyPageWithOkStatus() {

        Page<VillageSummaryResponse> emptyPage =
                Page.empty(PageRequest.of(0, 10));

        when(villageQueryService.searchPublishedVillages(
                null, null, 0, 10
        )).thenReturn(emptyPage);

        ResponseEntity<Page<VillageSummaryResponse>> response =
                villageController.listPublishedVillages(
                        null, null, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
        assertEquals(0, response.getBody().getTotalElements());

        verify(villageQueryService)
                .searchPublishedVillages(null, null, 0, 10);
    }

    @Test
    void shouldSearchVillagesByName() {

        Page<VillageSummaryResponse> villages =
                new PageImpl<>(List.of(village));

        when(villageQueryService.searchPublishedVillages(
                "Beita", null, 0, 10
        )).thenReturn(villages);

        ResponseEntity<Page<VillageSummaryResponse>> response =
                villageController.listPublishedVillages(
                        "Beita", null, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getTotalElements());

        verify(villageQueryService)
                .searchPublishedVillages("Beita", null, 0, 10);
    }

    @Test
    void shouldFilterVillagesByGovernorate() {

        Page<VillageSummaryResponse> villages =
                new PageImpl<>(List.of(village));

        when(villageQueryService.searchPublishedVillages(
                null, governorateId, 0, 10
        )).thenReturn(villages);

        ResponseEntity<Page<VillageSummaryResponse>> response =
                villageController.listPublishedVillages(
                        null, governorateId, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(governorateId,
                response.getBody().getContent().get(0).governorateId());

        verify(villageQueryService)
                .searchPublishedVillages(null, governorateId, 0, 10);
    }

    @Test
    void shouldSupportPagination() {

        Page<VillageSummaryResponse> villages =
                new PageImpl<>(
                        List.of(village),
                        PageRequest.of(1, 5),
                        12
                );

        when(villageQueryService.searchPublishedVillages(
                null, null, 1, 5
        )).thenReturn(villages);

        ResponseEntity<Page<VillageSummaryResponse>> response =
                villageController.listPublishedVillages(
                        null, null, 1, 5
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getNumber());
        assertEquals(5, response.getBody().getSize());
        assertEquals(12, response.getBody().getTotalElements());
        assertEquals(3, response.getBody().getTotalPages());

        verify(villageQueryService)
                .searchPublishedVillages(null, null, 1, 5);
    }

    @Test
    void shouldSupportCombinedSearchAndGovernorateFilter() {

        Page<VillageSummaryResponse> villages =
                new PageImpl<>(List.of(village));

        when(villageQueryService.searchPublishedVillages(
                "Beita", governorateId, 0, 10
        )).thenReturn(villages);

        ResponseEntity<Page<VillageSummaryResponse>> response =
                villageController.listPublishedVillages(
                        "Beita", governorateId, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getTotalElements());

        verify(villageQueryService)
                .searchPublishedVillages(
                        "Beita", governorateId, 0, 10
                );
    }
}