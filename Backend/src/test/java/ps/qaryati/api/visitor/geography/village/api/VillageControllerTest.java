package ps.qaryati.api.visitor.geography.village.api;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.visitor.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.visitor.geography.village.application.VillageQueryService;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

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
    private UUID governorateId;

    @Test
    void shouldLinkToCatalogPagesAndVillageDetails() throws Exception {
        String search = "بيت + & # ?";
        when(villageQueryService.searchPublishedVillages(search, governorateId, 1, 1))
                .thenReturn(new PageImpl<>(List.of(village), PageRequest.of(1, 1), 3));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(villageController).build();
        String prefix = VILLAGES_ENDPOINT + "?governorateId=" + governorateId;
        String suffix = "&size=1&name=%D8%A8%D9%8A%D8%AA%20%2B%20%26%20%23%20%3F";
        mvc.perform(get(VILLAGES_ENDPOINT).param("name", search)
                        .param("governorateId", governorateId.toString()).param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0]._links.self.href").value(VILLAGES_ENDPOINT + "/" + village.id()))
                .andExpect(jsonPath("$.pageable.pageNumber").value(1))
                .andExpect(jsonPath("$._links.self.href").value(prefix + "&page=1" + suffix))
                .andExpect(jsonPath("$._links.prev.href").value(prefix + "&page=0" + suffix))
                .andExpect(jsonPath("$._links.next.href").value(prefix + "&page=2" + suffix))
                .andExpect(jsonPath("$._links.next.method").value("GET"));
    }

    @Test
    void shouldLinkVillageDetailsToTimelineAndNearby() throws Exception {
        when(villageQueryService.getPublishedVillageById(village.id())).thenReturn(villageDetails);
        MockMvcBuilders.standaloneSetup(villageController).build()
                .perform(get(VILLAGES_ENDPOINT + "/" + village.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href").value(VILLAGES_ENDPOINT + "/" + village.id()))
                .andExpect(jsonPath("$._links.timeline.href").value(VILLAGES_ENDPOINT + "/" + village.id() + "/timeline"))
                .andExpect(jsonPath("$._links.timeline.method").value("GET"))
                .andExpect(jsonPath("$._links.nearby.method").value("GET"));
    }

    @BeforeEach
    void setUp() {

        governorateId = UUID.randomUUID();

        village = new VillageSummaryResponse(
                UUID.randomUUID(),
                "بيتا",
                "Beita",
                governorateId,
                new BigDecimal("32.000000"),
                new BigDecimal("35.000000")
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
                "MUNICIPALITY",
                new VillageHighlights(List.of(), List.of(), List.of(), List.of(), List.of())
        );
    }

    // =====================================================
    // PR #8 — VILLAGE LISTING, SEARCH AND PAGINATION
    // =====================================================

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

        ResponseEntity<VillageCatalogPage> response =
                villageController.listPublishedVillages(
                        null, null, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().totalElements());
        assertEquals(village, response.getBody().content().get(0));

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

        ResponseEntity<VillageCatalogPage> response =
                villageController.listPublishedVillages(
                        null, null, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().empty());
        assertEquals(0, response.getBody().totalElements());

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

        ResponseEntity<VillageCatalogPage> response =
                villageController.listPublishedVillages(
                        "Beita", null, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().totalElements());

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

        ResponseEntity<VillageCatalogPage> response =
                villageController.listPublishedVillages(
                        null, governorateId, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertEquals(
                governorateId,
                response.getBody().content().get(0).governorateId()
        );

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

        ResponseEntity<VillageCatalogPage> response =
                villageController.listPublishedVillages(
                        null, null, 1, 5
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().number());
        assertEquals(5, response.getBody().size());
        assertEquals(12, response.getBody().totalElements());
        assertEquals(3, response.getBody().totalPages());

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

        ResponseEntity<VillageCatalogPage> response =
                villageController.listPublishedVillages(
                        "Beita", governorateId, 0, 10
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().totalElements());

        verify(villageQueryService)
                .searchPublishedVillages(
                        "Beita", governorateId, 0, 10
                );
    }

    // =====================================================
    // PR #10 — VILLAGE DETAILS
    // =====================================================

    @Test
    void shouldReturnPublishedVillageDetailsWithOkStatus() {

        UUID villageId = village.id();

        when(villageQueryService.getPublishedVillageById(villageId))
                .thenReturn(villageDetails);

        ResponseEntity<VillageDetailsResponse> response =
                villageController.getPublishedVillageById(villageId);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(villageDetails, response.getBody());
        assertEquals(villageId, response.getBody().id());
        assertEquals("بيتا", response.getBody().arabicName());
        assertEquals("Beita", response.getBody().englishName());

        verify(villageQueryService)
                .getPublishedVillageById(villageId);
    }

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
