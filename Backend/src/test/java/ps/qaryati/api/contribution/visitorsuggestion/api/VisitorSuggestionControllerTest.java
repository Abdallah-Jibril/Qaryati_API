
package ps.qaryati.api.contribution.visitorsuggestion.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ps.qaryati.api.contribution.visitorsuggestion.api.dto.VillageCorrectionSuggestionRequest;
import ps.qaryati.api.contribution.visitorsuggestion.application.VisitorSuggestionCommandService;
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

    @Test
    void shouldRejectCorrectionWithInvalidLatitude()
            throws Exception {

        String requestBody = correctionRequest("latitude", "200");

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectCorrectionWithInvalidLongitude()
            throws Exception {

        String requestBody = correctionRequest("longitude", "-190");

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectCorrectionWithNonNumericElevation()
            throws Exception {

        String requestBody = correctionRequest("elevationMeters", "abc");

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectCorrectionWithNegativeLandArea()
            throws Exception {

        String requestBody = correctionRequest("landAreaDunams", "-10");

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

    @Test
    void shouldRejectElevationAboveMaximum()
            throws Exception {

        String requestBody = correctionRequest(
                "elevationMeters",
                "1000000"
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
    void shouldRejectLandAreaAboveMaximum()
            throws Exception {

        String requestBody = correctionRequest(
                "landAreaDunams",
                "1000000000000"
        );

        mockMvc.perform(
                        post(CORRECTION_ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }
}
