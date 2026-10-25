package ps.qaryati.api.geography.village.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.application.VillageQueryService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VillageControllerTest {

    @Mock
    private VillageQueryService villageQueryService;

    @InjectMocks
    private VillageController villageController;

    private VillageSummaryResponse village;

    @BeforeEach
    void setUp() {
        village = new VillageSummaryResponse(
                UUID.randomUUID(),
                "بيتا",
                "Beita",
                UUID.randomUUID()
        );
    }

    @Test
    void shouldReturnPublishedVillagesWithOkStatus() {

        when(villageQueryService.listPublishedVillages())
                .thenReturn(List.of(village));

        ResponseEntity<List<VillageSummaryResponse>> response =
                villageController.listPublishedVillages();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(village), response.getBody());

        verify(villageQueryService).listPublishedVillages();
    }

    @Test
    void shouldReturnEmptyListWithOkStatus() {

        when(villageQueryService.listPublishedVillages())
                .thenReturn(List.of());

        ResponseEntity<List<VillageSummaryResponse>> response =
                villageController.listPublishedVillages();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(List.of(), response.getBody());

        verify(villageQueryService).listPublishedVillages();
    }
}