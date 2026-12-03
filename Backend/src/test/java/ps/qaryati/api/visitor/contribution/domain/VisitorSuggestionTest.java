package ps.qaryati.api.visitor.contribution.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VisitorSuggestionTest {

    @ParameterizedTest
    @CsvSource({"true,false", "false,true"})
    void rejectsReplacementOfRecordedVisitorOrProviderData(boolean hasDetails, boolean hasEvidence) {
        var suggestion = createSuggestion("بتير", "Battir", null, null);
        var details = new VillageProposal("Visitor history", null, null, null, null, null, null);
        var evidence = new WikidataEvidence("Q2915285", "Q247037", Instant.EPOCH,
                new BigDecimal("31.724722"), new BigDecimal("35.136667"), null, null, null);
        suggestion.recordNewVillageDetails(hasDetails ? details : null, hasEvidence ? evidence : null);
        assertThrows(IllegalStateException.class, () -> suggestion.recordNewVillageDetails(details, evidence));
        assertEquals(hasDetails ? details : null, suggestion.getVisitorDetails());
        assertEquals(hasEvidence ? evidence : null, suggestion.getWikidataEvidence());
    }

    @Test
    void rejectsAddingEvidenceAfterReview() {
        var suggestion = createSuggestion("بتير", "Battir", null, null);
        suggestion.accept(Instant.EPOCH);
        assertThrows(IllegalStateException.class, () -> suggestion.recordNewVillageDetails(null, null));
        assertEquals(SuggestionStatus.ACCEPTED, suggestion.getStatus());
        assertNull(suggestion.getWikidataEvidence());
    }

    @Test
    void rejectsAddingNewVillageDetailsToCorrection() {
        var suggestion = VisitorSuggestion.createCorrection(UUID.randomUUID(), "englishName", "Battir",
                SuggestionSourceType.BOOK, "Fixture", null, null);
        assertThrows(IllegalStateException.class, () -> suggestion.recordNewVillageDetails(null, null));
        assertEquals(SuggestionType.CORRECTION, suggestion.getType());
        assertNull(suggestion.getVisitorDetails());
    }

    private VisitorSuggestion createSuggestion(
            UUID governorateId,
            String arabicName,
            String englishName,
            SuggestionSourceType sourceType,
            String sourceValue,
            String sourceTitle,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
        return VisitorSuggestion.createNewVillage(
                governorateId,
                arabicName,
                englishName,
                sourceType,
                sourceValue,
                sourceTitle,
                "Test location",
                latitude,
                longitude,
                "Test explanation"
        );
    }

    private VisitorSuggestion createSuggestion(
            String arabicName,
            String englishName,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
        return createSuggestion(
                UUID.randomUUID(),
                arabicName,
                englishName,
                SuggestionSourceType.URL,
                "https://example.org",
                "Test Source",
                latitude,
                longitude
        );
    }

    // =====================================================
    // New Village Suggestion Tests
    // =====================================================

    @Test
    void shouldCreateNewVillageSuggestionSuccessfully() {
        UUID governorateId = UUID.randomUUID();

        VisitorSuggestion suggestion = createSuggestion(
                governorateId,
                "قرية اختبار",
                "Test Village",
                SuggestionSourceType.URL,
                "https://example.org",
                "Test Source",
                new BigDecimal("31.500000"),
                new BigDecimal("35.200000")
        );

        assertAll(
                () -> assertEquals(governorateId, suggestion.getGovernorateId()),
                () -> assertEquals(SuggestionType.NEW_VILLAGE, suggestion.getType()),
                () -> assertEquals(SuggestionStatus.SUBMITTED, suggestion.getStatus()),
                () -> assertEquals(SuggestionSourceType.URL, suggestion.getSourceType()),
                () -> assertEquals("https://example.org", suggestion.getSourceValue()),
                () -> assertEquals("Test Source", suggestion.getSourceTitle()),
                () -> assertEquals("قرية اختبار", suggestion.getSuggestedArabicName()),
                () -> assertEquals("Test Village", suggestion.getSuggestedEnglishName()),
                () -> assertEquals("Test location", suggestion.getLocationDescription()),
                () -> assertEquals(new BigDecimal("31.500000"), suggestion.getLatitude()),
                () -> assertEquals(new BigDecimal("35.200000"), suggestion.getLongitude()),
                () -> assertEquals("Test explanation", suggestion.getExplanation()),
                () -> assertNull(suggestion.getVillageId()),
                () -> assertNull(suggestion.getFieldName()),
                () -> assertNull(suggestion.getProposedValue()),
                () -> assertNull(suggestion.getRejectionReason()),
                () -> assertNull(suggestion.getReviewedAt()),
                () -> assertNotNull(suggestion.getSubmittedAt())
        );
    }

    @Test
    void shouldSetSubmissionTimestamp() {
        Instant before = Instant.now();

        VisitorSuggestion suggestion =
                createSuggestion("قرية اختبار", "Test Village", null, null);

        Instant after = Instant.now();

        assertFalse(suggestion.getSubmittedAt().isBefore(before));
        assertFalse(suggestion.getSubmittedAt().isAfter(after));
    }

    @Test
    void shouldTrimRequiredTextFields() {
        VisitorSuggestion suggestion = createSuggestion(
                UUID.randomUUID(),
                "  قرية اختبار  ",
                "  Test Village  ",
                SuggestionSourceType.URL,
                "  https://example.org  ",
                "Test Source",
                null,
                null
        );

        assertEquals("قرية اختبار", suggestion.getSuggestedArabicName());
        assertEquals("Test Village", suggestion.getSuggestedEnglishName());
        assertEquals("https://example.org", suggestion.getSourceValue());
    }

    @Test
    void shouldRejectMissingGovernorate() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        null,
                        "قرية اختبار",
                        "Test Village",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        "Test Source",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectNullArabicName() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(null, "Test Village", null, null)
        );
    }

    @Test
    void shouldRejectBlankArabicName() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion("   ", "Test Village", null, null)
        );
    }

    @Test
    void shouldRejectNullEnglishName() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion("قرية اختبار", null, null, null)
        );
    }

    @Test
    void shouldRejectBlankEnglishName() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion("قرية اختبار", "   ", null, null)
        );
    }

    @Test
    void shouldRejectNullSourceType() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        UUID.randomUUID(),
                        "قرية اختبار",
                        "Test Village",
                        null,
                        "https://example.org",
                        "Test Source",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectNullSourceValue() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        UUID.randomUUID(),
                        "قرية اختبار",
                        "Test Village",
                        SuggestionSourceType.URL,
                        null,
                        "Test Source",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectBlankSourceValue() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        UUID.randomUUID(),
                        "قرية اختبار",
                        "Test Village",
                        SuggestionSourceType.URL,
                        "   ",
                        "Test Source",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectArabicNameLongerThan100Characters() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion("ا".repeat(101), "Test Village", null, null)
        );
    }

    @Test
    void shouldRejectEnglishNameLongerThan100Characters() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion("قرية اختبار", "A".repeat(101), null, null)
        );
    }

    @Test
    void shouldRejectSourceTitleLongerThan100Characters() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        UUID.randomUUID(),
                        "قرية اختبار",
                        "Test Village",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        "A".repeat(101),
                        null,
                        null
                )
        );
    }

    @Test
    void shouldAcceptNullSourceTitle() {
        VisitorSuggestion suggestion = createSuggestion(
                UUID.randomUUID(),
                "قرية اختبار",
                "Test Village",
                SuggestionSourceType.URL,
                "https://example.org",
                null,
                null,
                null
        );

        assertNull(suggestion.getSourceTitle());
    }

    @Test
    void shouldRejectLatitudeWithoutLongitude() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        "قرية اختبار",
                        "Test Village",
                        new BigDecimal("31.5"),
                        null
                )
        );
    }

    @Test
    void shouldRejectLongitudeWithoutLatitude() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        "قرية اختبار",
                        "Test Village",
                        null,
                        new BigDecimal("35.2")
                )
        );
    }

    @Test
    void shouldRejectLatitudeBelowMinimum() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        "قرية اختبار",
                        "Test Village",
                        new BigDecimal("-90.000001"),
                        new BigDecimal("35")
                )
        );
    }

    @Test
    void shouldRejectLatitudeAboveMaximum() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        "قرية اختبار",
                        "Test Village",
                        new BigDecimal("90.000001"),
                        new BigDecimal("35")
                )
        );
    }

    @Test
    void shouldRejectLongitudeBelowMinimum() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        "قرية اختبار",
                        "Test Village",
                        new BigDecimal("31"),
                        new BigDecimal("-180.000001")
                )
        );
    }

    @Test
    void shouldRejectLongitudeAboveMaximum() {
        assertThrows(IllegalArgumentException.class, () ->
                createSuggestion(
                        "قرية اختبار",
                        "Test Village",
                        new BigDecimal("31"),
                        new BigDecimal("180.000001")
                )
        );
    }

    @Test
    void shouldAcceptMinimumCoordinateBoundaries() {
        VisitorSuggestion suggestion = createSuggestion(
                "قرية اختبار",
                "Test Village",
                new BigDecimal("-90"),
                new BigDecimal("-180")
        );

        assertEquals(new BigDecimal("-90"), suggestion.getLatitude());
        assertEquals(new BigDecimal("-180"), suggestion.getLongitude());
    }

    @Test
    void shouldAcceptMaximumCoordinateBoundaries() {
        VisitorSuggestion suggestion = createSuggestion(
                "قرية اختبار",
                "Test Village",
                new BigDecimal("90"),
                new BigDecimal("180")
        );

        assertEquals(new BigDecimal("90"), suggestion.getLatitude());
        assertEquals(new BigDecimal("180"), suggestion.getLongitude());
    }

    @Test
    void shouldAcceptMissingCoordinates() {
        VisitorSuggestion suggestion =
                createSuggestion("قرية اختبار", "Test Village", null, null);

        assertNull(suggestion.getLatitude());
        assertNull(suggestion.getLongitude());
    }

    @Test
    void shouldAcceptNamesWithExactly100Characters() {
        String arabicName = "ا".repeat(100);
        String englishName = "A".repeat(100);

        VisitorSuggestion suggestion =
                createSuggestion(arabicName, englishName, null, null);

        assertEquals(arabicName, suggestion.getSuggestedArabicName());
        assertEquals(englishName, suggestion.getSuggestedEnglishName());
    }

    @Test
    void shouldAcceptSourceTitleWithExactly100Characters() {
        String title = "A".repeat(100);

        VisitorSuggestion suggestion = createSuggestion(
                UUID.randomUUID(),
                "قرية اختبار",
                "Test Village",
                SuggestionSourceType.URL,
                "https://example.org",
                title,
                null,
                null
        );

        assertEquals(title, suggestion.getSourceTitle());
    }

    // =====================================================
    // Village Correction Suggestion Tests
    // =====================================================

    private VisitorSuggestion createCorrection(
            UUID villageId,
            String fieldName,
            String proposedValue,
            SuggestionSourceType sourceType,
            String sourceValue,
            String sourceTitle,
            String explanation
    ) {
        return VisitorSuggestion.createCorrection(
                villageId,
                fieldName,
                proposedValue,
                sourceType,
                sourceValue,
                sourceTitle,
                explanation
        );
    }

    @Test
    void shouldCreateCorrectionSuccessfully() {
        UUID villageId = UUID.randomUUID();

        VisitorSuggestion suggestion = createCorrection(
                villageId,
                "englishName",
                "Corrected Village Name",
                SuggestionSourceType.URL,
                "https://example.org",
                "Test Source",
                "Correcting village name"
        );

        assertAll(
                () -> assertEquals(villageId, suggestion.getVillageId()),
                () -> assertEquals(SuggestionType.CORRECTION, suggestion.getType()),
                () -> assertEquals(SuggestionStatus.SUBMITTED, suggestion.getStatus()),
                () -> assertEquals("englishName", suggestion.getFieldName()),
                () -> assertEquals("Corrected Village Name", suggestion.getProposedValue()),
                () -> assertEquals(SuggestionSourceType.URL, suggestion.getSourceType()),
                () -> assertEquals("https://example.org", suggestion.getSourceValue()),
                () -> assertEquals("Test Source", suggestion.getSourceTitle()),
                () -> assertEquals("Correcting village name", suggestion.getExplanation()),
                () -> assertNotNull(suggestion.getSubmittedAt()),
                () -> assertNull(suggestion.getGovernorateId()),
                () -> assertNull(suggestion.getSuggestedArabicName()),
                () -> assertNull(suggestion.getSuggestedEnglishName()),
                () -> assertNull(suggestion.getReviewedAt())
        );
    }

    @Test
    void shouldTrimCorrectionFields() {
        VisitorSuggestion suggestion = createCorrection(
                UUID.randomUUID(),
                "  englishName  ",
                "  Corrected Name  ",
                SuggestionSourceType.URL,
                "  https://example.org  ",
                "Test Source",
                "Explanation"
        );

        assertEquals("englishName", suggestion.getFieldName());
        assertEquals("Corrected Name", suggestion.getProposedValue());
        assertEquals("https://example.org", suggestion.getSourceValue());
    }

    @Test
    void shouldRejectCorrectionWithoutVillageId() {
        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        null,
                        "englishName",
                        "Corrected Name",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionWithBlankFieldName() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "   ",
                        "Corrected Name",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionWithBlankProposedValue() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "englishName",
                        "   ",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectUnsupportedCorrectionField() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "status",
                        "PUBLISHED",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionWithoutSourceType() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "englishName",
                        "Corrected Name",
                        null,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionWithoutSourceValue() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "englishName",
                        "Corrected Name",
                        SuggestionSourceType.URL,
                        "   ",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionNameLongerThan100Characters() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "englishName",
                        "A".repeat(101),
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldAcceptCorrectionNameWithExactly100Characters() {
        String name = "A".repeat(100);

        VisitorSuggestion suggestion = createCorrection(
                UUID.randomUUID(),
                "englishName",
                name,
                SuggestionSourceType.URL,
                "https://example.org",
                null,
                null
        );

        assertEquals(name, suggestion.getProposedValue());
    }

    @Test
    void shouldRejectCorrectionSourceTitleLongerThan100Characters() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "englishName",
                        "Corrected Name",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        "A".repeat(101),
                        null
                )
        );
    }
    @Test
    void shouldRejectCorrectionLatitudeOutOfRange() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "latitude",
                        "200",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionLongitudeOutOfRange() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "longitude",
                        "-190",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionNonNumericElevation() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "elevationMeters",
                        "abc",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectCorrectionNegativeLandArea() {
        UUID villageId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                createCorrection(
                        villageId,
                        "landAreaDunams",
                        "-10",
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }
    @ParameterizedTest
    @CsvSource({
            "latitude, -90",
            "latitude, 90",
            "longitude, -180",
            "longitude, 180",
            "elevationMeters, -999999.99",
            "elevationMeters, 999999.99",
            "landAreaDunams, 0.01",
            "landAreaDunams, 999999999999.99"
    })
    void shouldAcceptValidNumericCorrectionBoundaries(
            String fieldName,
            String proposedValue
    ) {
        UUID villageId = UUID.randomUUID();

        VisitorSuggestion suggestion = createCorrection(
                villageId,
                fieldName,
                proposedValue,
                SuggestionSourceType.URL,
                "https://example.org",
                null,
                null
        );

        assertEquals(fieldName, suggestion.getFieldName());
        assertEquals(proposedValue, suggestion.getProposedValue());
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
            "landAreaDunams, 1000000000000"
    })
    void shouldRejectInvalidNumericCorrectionBoundaries(
            String fieldName,
            String proposedValue
    ) {
        UUID villageId = UUID.randomUUID();

        assertThrows(
                IllegalArgumentException.class,
                () -> createCorrection(
                        villageId,
                        fieldName,
                        proposedValue,
                        SuggestionSourceType.URL,
                        "https://example.org",
                        null,
                        null
                )
        );
    }
}

