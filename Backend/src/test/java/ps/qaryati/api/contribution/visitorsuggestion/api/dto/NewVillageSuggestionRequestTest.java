package ps.qaryati.api.contribution.visitorsuggestion.api.dto;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NewVillageSuggestionRequestTest {

    private NewVillageSuggestionRequest createRequest(
            BigDecimal latitude,
            BigDecimal longitude
    ) {
        return new NewVillageSuggestionRequest(
                UUID.randomUUID(),
                "قرية اختبار",
                "Test Village",
                SuggestionSourceType.URL,
                "https://example.org",
                "Test Source",
                "Test location",
                latitude,
                longitude,
                "Test explanation"
        );
    }

    @Test
    void shouldAcceptBothCoordinatesMissing() {

        NewVillageSuggestionRequest request =
                createRequest(null, null);

        assertTrue(request.isCoordinatesValid());
    }

    @Test
    void shouldAcceptBothCoordinatesProvided() {

        NewVillageSuggestionRequest request =
                createRequest(
                        new BigDecimal("31.500000"),
                        new BigDecimal("35.200000")
                );

        assertTrue(request.isCoordinatesValid());
    }

    @Test
    void shouldRejectLatitudeWithoutLongitude() {

        NewVillageSuggestionRequest request =
                createRequest(
                        new BigDecimal("31.500000"),
                        null
                );

        assertFalse(request.isCoordinatesValid());
    }

    @Test
    void shouldRejectLongitudeWithoutLatitude() {

        NewVillageSuggestionRequest request =
                createRequest(
                        null,
                        new BigDecimal("35.200000")
                );

        assertFalse(request.isCoordinatesValid());
    }
}