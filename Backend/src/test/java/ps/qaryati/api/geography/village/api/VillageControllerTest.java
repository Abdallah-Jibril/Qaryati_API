package ps.qaryati.api.geography.village.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class VillageControllerTest {

    private static final String VILLAGES_ENDPOINT =
            "/api/v1/geography/villages";

    @Mock
    private VillageQueryService villageQueryService;

    @InjectMocks
    private VillageController villageController;

    private VillageSummaryResponse village;

    private VillageDetailsResponse villageDetails;

    @BeforeEach
    void setUp() {

        village = new VillageSummaryResponse(
                UUID.randomUUID(),
                "بيتا",
                "Beita",
                UUID.randomUUID()
        );

        villageDetails = new VillageDetailsResponse(
                village.id(),
                village.governorateId(),
                "بيتا",
                "Beita",
                new BigDecimal("32.000000"),
                new BigDecimal("35.000000"),
                "Village name origin",
                "Near Nablus",
                new BigDecimal("500.00"),
                new BigDecimal("10000.00"),
                "Historical information",
                "Beita Municipality",
                "MUNICIPALITY"
        );
    }

    // =====================================================
    // TEST 1: Return published villages with HTTP 200
    // =====================================================

    @Test
    void shouldReturnPublishedVillagesWithOkStatus() {

        when(villageQueryService.listPublishedVillages())
                .thenReturn(List.of(village));

        ResponseEntity<List<VillageSummaryResponse>> response =
                villageController.listPublishedVillages();

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                List.of(village),
                response.getBody()
        );

        verify(villageQueryService)
                .listPublishedVillages();
    }

    // =====================================================
    // TEST 2: Return empty list with HTTP 200
    // =====================================================

    @Test
    void shouldReturnEmptyListWithOkStatus() {

        when(villageQueryService.listPublishedVillages())
                .thenReturn(List.of());

        ResponseEntity<List<VillageSummaryResponse>> response =
                villageController.listPublishedVillages();

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                List.of(),
                response.getBody()
        );

        verify(villageQueryService)
                .listPublishedVillages();
    }

    // =====================================================
    // TEST 3: Return published village details with HTTP 200
    // =====================================================

    @Test
    void shouldReturnPublishedVillageDetailsWithOkStatus() {

        UUID villageId = village.id();

        when(villageQueryService.getPublishedVillageById(villageId))
                .thenReturn(villageDetails);

        ResponseEntity<VillageDetailsResponse> response =
                villageController.getPublishedVillageById(villageId);

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        assertEquals(
                villageDetails,
                response.getBody()
        );

        assertEquals(
                villageId,
                response.getBody().id()
        );

        assertEquals(
                "بيتا",
                response.getBody().arabicName()
        );

        assertEquals(
                "Beita",
                response.getBody().englishName()
        );

        verify(villageQueryService)
                .getPublishedVillageById(villageId);
    }

    // =====================================================
    // TEST 4: Propagate 404 exception from service
    // =====================================================

    @Test
    void shouldPropagateNotFoundWhenVillageDoesNotExist() {

        UUID villageId = UUID.randomUUID();

        when(villageQueryService.getPublishedVillageById(villageId))
                .thenThrow(
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Village not found"
                        )
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> villageController
                                .getPublishedVillageById(villageId)
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(villageQueryService)
                .getPublishedVillageById(villageId);
    }

    // =====================================================
    // TEST 5: Verify actual HTTP 404 response using MockMvc
    // =====================================================

    @Test
    void shouldReturnHttp404WhenVillageDoesNotExist() throws Exception {

        UUID villageId = UUID.randomUUID();

        when(villageQueryService.getPublishedVillageById(villageId))
                .thenThrow(
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Village not found"
                        )
                );

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(villageController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();

        mockMvc.perform(
                        get(
                                VILLAGES_ENDPOINT + "/{id}",
                                villageId
                        )
                )
                .andExpect(status().isNotFound());

        verify(villageQueryService)
                .getPublishedVillageById(villageId);
    }
}