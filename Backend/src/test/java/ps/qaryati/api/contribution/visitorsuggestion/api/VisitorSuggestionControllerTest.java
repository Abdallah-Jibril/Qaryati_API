
package ps.qaryati.api.contribution.visitorsuggestion.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ps.qaryati.api.contribution.visitorsuggestion.api.dto.VillageCorrectionSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.application.VisitorSuggestionCommandService;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VisitorSuggestionControllerTest {

    private static final String NEW_VILLAGE_ENDPOINT =
            "/api/v1/contribution/visitor-suggestions/new-village";

    private static final String CORRECTION_ENDPOINT =
            "/api/v1/contribution/visitor-suggestions/correction";

    private MockMvc mockMvc;
    private VisitorSuggestionCommandService suggestionService;

    @BeforeEach
    void setUp() {
        suggestionService = mock(VisitorSuggestionCommandService.class);

        VisitorSuggestionController controller =
                new VisitorSuggestionController(suggestionService);

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    private String validNewVillageRequest() {
        return """
                {
                  "governorateId": "%s",
                  "suggestedArabicName": "قرية اختبار",
                  "suggestedEnglishName": "Test Village",
                  "sourceType": "URL",
                  "sourceValue": "https://example.org",
                  "sourceTitle": "Test Source",
                  "locationDescription": "Test location",
                  "latitude": 31.500000,
                  "longitude": 35.200000,
                  "explanation": "Test explanation"
                }
                """.formatted(UUID.randomUUID());
    }

    @ParameterizedTest
    @ValueSource(strings = {NEW_VILLAGE_ENDPOINT, CORRECTION_ENDPOINT})
    void shouldReportUnreadableBodiesAndUnsupportedMedia(String endpoint) throws Exception {
        String valid = endpoint.equals(NEW_VILLAGE_ENDPOINT) ? validNewVillageRequest() : validCorrectionRequest();
        for (String body : new String[]{"", "{", valid.replace("\"URL\"", "\"INVALID\""),
                valid.replace("\"URL\"", "\"url\""),
                valid.replaceFirst("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}", "not-a-uuid")}) {
            mockMvc.perform(post(endpoint).contentType(MediaType.APPLICATION_JSON)
                            .header("X-Correlation-ID", "qa-invalid-body").content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(header().string("X-Correlation-ID", "qa-invalid-body"))
                    .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"))
                    .andExpect(jsonPath("$.correlationId").value("qa-invalid-body"));
        }
        mockMvc.perform(post(endpoint).contentType(MediaType.TEXT_PLAIN).content(valid))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        verifyNoInteractions(suggestionService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"12.5", "true", "{}", "[]"})
    void shouldRejectNonStringCorrectionValues(String token) throws Exception {
        String body = validCorrectionRequest().replace("\"Corrected Village Name\"", token);
        mockMvc.perform(post(CORRECTION_ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        verifyNoInteractions(suggestionService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"arabicName", "englishName"})
    void shouldValidateCorrectedNameLengthAfterTrimming(String fieldName) throws Exception {
        String body = validCorrectionRequest().replace("englishName", fieldName);
        mockMvc.perform(post(CORRECTION_ENDPOINT).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("Corrected Village Name", " " + "a".repeat(101) + " ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("proposedValueValid"));
        verifyNoInteractions(suggestionService);

        when(suggestionService.submitCorrection(any(), anyString())).thenReturn(UUID.randomUUID());
        mockMvc.perform(post(CORRECTION_ENDPOINT).contentType(MediaType.APPLICATION_JSON)
                        .content(body.replace("Corrected Village Name", " " + "a".repeat(100) + " ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$._links.village.method").value("GET"));
    }

    private String validCorrectionRequest() {
        return """
                {
                  "villageId": "%s",
                  "fieldName": "englishName",
                  "proposedValue": "Corrected Village Name",
                  "sourceType": "URL",
                  "sourceValue": "https://example.org",
                  "sourceTitle": "Test Source",
                  "explanation": "Correcting the village name"
                }
                """.formatted(UUID.randomUUID());
    }

    private String correctionRequest(
            String fieldName,
            String proposedValue
    ) {
        return validCorrectionRequest()
                .replace(
                        "\"fieldName\": \"englishName\"",
                        "\"fieldName\": \"" + fieldName + "\""
                )
                .replace(
                        "\"proposedValue\": \"Corrected Village Name\"",
                        "\"proposedValue\": \"" + proposedValue + "\""
                );
    }

    // =====================================================
    // New Village Suggestion Tests
    // =====================================================

    @Test
    void shouldReturnCreatedWhenSuggestionSubmittedSuccessfully()
            throws Exception {

        UUID suggestionId = UUID.randomUUID();

        when(suggestionService.submitNewVillage(any(), anyString()))
                .thenReturn(suggestionId);

        mockMvc.perform(
                        post(NEW_VILLAGE_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validNewVillageRequest())
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$._links.villages.href").value("/api/v1/geography/villages"))
                .andExpect(jsonPath("$.id").value(suggestionId.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        verify(suggestionService, times(1))
                .submitNewVillage(any(), anyString());
    }

    @Test
    void shouldRejectMissingRequiredFields() throws Exception {

        mockMvc.perform(
                        post(NEW_VILLAGE_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectInvalidCoordinates() throws Exception {

        String requestBody = validNewVillageRequest()
                .replace("31.500000", "100.000000");

        mockMvc.perform(
                        post(NEW_VILLAGE_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectIncompleteCoordinates() throws Exception {

        String requestBody = validNewVillageRequest()
                .replace(
                        "\"longitude\": 35.200000,",
                        "\"longitude\": null,"
                );

        mockMvc.perform(
                        post(NEW_VILLAGE_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    // =====================================================
    // Village Correction Suggestion Tests
    // =====================================================

    @Test
    void shouldReturnCreatedWhenCorrectionSubmittedSuccessfully()
            throws Exception {

        UUID suggestionId = UUID.randomUUID();

        when(suggestionService.submitCorrection(any(), anyString()))
                .thenReturn(suggestionId);

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validCorrectionRequest())
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$._links.village.method").value("GET"))
                .andExpect(jsonPath("$.id").value(suggestionId.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        verify(suggestionService, times(1))
                .submitCorrection(
                        any(VillageCorrectionSuggestionRequest.class),
                        anyString()
                );
    }

    @Test
    void shouldRejectCorrectionWithMissingRequiredFields()
            throws Exception {

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectCorrectionWithBlankProposedValue()
            throws Exception {

        String requestBody = validCorrectionRequest()
                .replace(
                        "\"Corrected Village Name\"",
                        "\"   \""
                );

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectCorrectionWithLongFieldName()
            throws Exception {

        String longFieldName = "a".repeat(61);

        String requestBody = validCorrectionRequest()
                .replace("englishName", longFieldName);

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectUnsupportedCorrectionField()
            throws Exception {

        String requestBody = validCorrectionRequest()
                .replace(
                        "\"englishName\"",
                        "\"status\""
                );

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    // =====================================================
    // Numeric Validation Tests
    // =====================================================

    @ParameterizedTest
    @CsvSource({
            "latitude, 200",
            "longitude, -190",
            "elevationMeters, abc",
            "landAreaDunams, -10",
            "elevationMeters, 1000000",
            "landAreaDunams, 1000000000000"
    })
    void shouldRejectCorrectionWithInvalidNumericValue(
            String fieldName,
            String proposedValue
    ) throws Exception {

        String requestBody = correctionRequest(fieldName, proposedValue);

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    // =====================================================
    // Numeric Boundary Tests
    // =====================================================

    @Test
    void shouldAcceptLatitudeWithTrailingZeros()
            throws Exception {

        UUID suggestionId = UUID.randomUUID();

        when(suggestionService.submitCorrection(any(), anyString()))
                .thenReturn(suggestionId);

        String requestBody = correctionRequest(
                "latitude",
                "31.5000000"
        );

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(suggestionId.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        verify(suggestionService, times(1))
                .submitCorrection(
                        any(VillageCorrectionSuggestionRequest.class),
                        anyString()
                );
    }

    @Test
    void shouldAcceptElevationWithTrailingZeros()
            throws Exception {

        UUID suggestionId = UUID.randomUUID();

        when(suggestionService.submitCorrection(any(), anyString()))
                .thenReturn(suggestionId);

        String requestBody = correctionRequest(
                "elevationMeters",
                "450.000"
        );

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(suggestionId.toString()))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        verify(suggestionService, times(1))
                .submitCorrection(
                        any(VillageCorrectionSuggestionRequest.class),
                        anyString()
                );
    }
}
