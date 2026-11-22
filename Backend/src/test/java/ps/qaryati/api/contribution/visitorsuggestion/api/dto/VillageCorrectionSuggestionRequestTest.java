package ps.qaryati.api.contribution.visitorsuggestion.api.dto;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ps.qaryati.api.contribution.visitorsuggestion.domain.SuggestionSourceType;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VillageCorrectionSuggestionRequestTest {

    private VillageCorrectionSuggestionRequest request(
            String fieldName,
            String proposedValue
    ) {
        return new VillageCorrectionSuggestionRequest(
                UUID.randomUUID(),
                fieldName,
                proposedValue,
                SuggestionSourceType.URL,
                "https://example.org",
                null,
                null
        );
    }

    @ParameterizedTest
    @CsvSource({
            "latitude, -90",
            "latitude, 90",
            "latitude, 31.5000000",
            "longitude, -180",
            "longitude, 180",
            "longitude, 35.5000000",
            "elevationMeters, -999999.99",
            "elevationMeters, 999999.99",
            "elevationMeters, 450.000",
            "landAreaDunams, 0.01",
            "landAreaDunams, 999999999999.99"
    })
    void shouldAcceptValidNumericValues(
            String fieldName,
            String proposedValue
    ) {
        assertTrue(request(fieldName, proposedValue).isProposedValueValid());
    }

    @ParameterizedTest
    @CsvSource({
            "latitude, -90.000001",
            "latitude, 90.000001",
            "latitude, 31.1234567",
            "longitude, -180.000001",
            "longitude, 180.000001",
            "longitude, 35.1234567",
            "elevationMeters, 1.123",
            "elevationMeters, 1000000",
            "elevationMeters, -1000000",
            "landAreaDunams, 0",
            "landAreaDunams, -1",
            "landAreaDunams, 1.123",
            "landAreaDunams, 1000000000000",
            "latitude, abc",
            "longitude, abc",
            "elevationMeters, abc",
            "landAreaDunams, abc"
    })
    void shouldRejectInvalidNumericValues(
            String fieldName,
            String proposedValue
    ) {
        assertFalse(request(fieldName, proposedValue).isProposedValueValid());
    }

    @ParameterizedTest
    @CsvSource({
            "arabicName, اسم جديد",
            "englishName, New Name",
            "nameOrigin, Historical origin",
            "locationDescription, Near the city"
    })
    void shouldAcceptNonNumericFields(
            String fieldName,
            String proposedValue
    ) {
        assertTrue(request(fieldName, proposedValue).isProposedValueValid());
    }
}