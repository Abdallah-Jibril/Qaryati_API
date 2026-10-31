package ps.qaryati.api.contribution.visitorsuggestion.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VisitorSuggestionTest {

    private static final UUID GOVERNORATE_ID = UUID.randomUUID();

    private VisitorSuggestion createValidSuggestion() {
        return VisitorSuggestion.createNewVillage(
                GOVERNORATE_ID,
                "سبسطية",
                "Sebastia",
                SuggestionSourceType.URL,
                "https://example.com/source",
                "Historical Source",
                "Near Nablus",
                new BigDecimal("32.275000"),
                new BigDecimal("35.200000"),
                "Suggested village information"
        );
    }

    @Test
    void shouldCreateNewVillageSuggestionWithSubmittedStatus() {
        VisitorSuggestion suggestion = createValidSuggestion();

        assertAll(
                () -> assertEquals(
                        SuggestionType.NEW_VILLAGE,
                        suggestion.getType()
                ),
                () -> assertEquals(
                        SuggestionStatus.SUBMITTED,
                        suggestion.getStatus()
                ),
                () -> assertEquals(
                        GOVERNORATE_ID,
                        suggestion.getGovernorateId()
                ),
                () -> assertEquals(
                        "سبسطية",
                        suggestion.getSuggestedArabicName()
                ),
                () -> assertEquals(
                        "Sebastia",
                        suggestion.getSuggestedEnglishName()
                ),
                () -> assertEquals(
                        SuggestionSourceType.URL,
                        suggestion.getSourceType()
                ),
                () -> assertNotNull(suggestion.getSubmittedAt()),
                () -> assertNull(suggestion.getReviewedAt()),
                () -> assertNull(suggestion.getVillageId()),
                () -> assertNull(suggestion.getFieldName()),
                () -> assertNull(suggestion.getProposedValue())
        );
    }

    @Test
    void shouldRejectMissingGovernorate() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        null,
                        "سبسطية",
                        "Sebastia",
                        SuggestionSourceType.URL,
                        "https://example.com",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectBlankArabicName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "   ",
                        "Sebastia",
                        SuggestionSourceType.URL,
                        "https://example.com",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectBlankEnglishName() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "سبسطية",
                        "",
                        SuggestionSourceType.URL,
                        "https://example.com",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectMissingSourceType() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "سبسطية",
                        "Sebastia",
                        null,
                        "https://example.com",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectBlankSourceValue() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "سبسطية",
                        "Sebastia",
                        SuggestionSourceType.URL,
                        "   ",
                        null,
                        null,
                        null,
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectLatitudeWithoutLongitude() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "سبسطية",
                        "Sebastia",
                        SuggestionSourceType.URL,
                        "https://example.com",
                        null,
                        null,
                        new BigDecimal("32.275000"),
                        null,
                        null
                )
        );
    }

    @Test
    void shouldRejectInvalidLatitude() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "سبسطية",
                        "Sebastia",
                        SuggestionSourceType.URL,
                        "https://example.com",
                        null,
                        null,
                        new BigDecimal("95.000000"),
                        new BigDecimal("35.200000"),
                        null
                )
        );
    }

    @Test
    void shouldRejectInvalidLongitude() {
        assertThrows(
                IllegalArgumentException.class,
                () -> VisitorSuggestion.createNewVillage(
                        GOVERNORATE_ID,
                        "سبسطية",
                        "Sebastia",
                        SuggestionSourceType.URL,
                        "https://example.com",
                        null,
                        null,
                        new BigDecimal("32.275000"),
                        new BigDecimal("190.000000"),
                        null
                )
        );
    }

    @Test
    void shouldTrimRequiredTextFields() {
        VisitorSuggestion suggestion = VisitorSuggestion.createNewVillage(
                GOVERNORATE_ID,
                "  سبسطية  ",
                "  Sebastia  ",
                SuggestionSourceType.URL,
                "  https://example.com  ",
                null,
                null,
                null,
                null,
                null
        );

        assertAll(
                () -> assertEquals(
                        "سبسطية",
                        suggestion.getSuggestedArabicName()
                ),
                () -> assertEquals(
                        "Sebastia",
                        suggestion.getSuggestedEnglishName()
                ),
                () -> assertEquals(
                        "https://example.com",
                        suggestion.getSourceValue()
                )
        );
    }
}