package ps.qaryati.api.contribution.visitorsuggestion.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import ps.qaryati.api.contribution.visitorsuggestion.application.VisitorSuggestionCommandService;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VisitorSuggestionControllerTest {

    private static final String ENDPOINT =
            "/api/v1/contribution/visitor-suggestions/new-village";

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

    private String validRequest() {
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

    @Test
    void shouldReturnCreatedWhenSuggestionSubmittedSuccessfully()
            throws Exception {

        UUID suggestionId = UUID.randomUUID();

        when(suggestionService.submitNewVillage(any(), anyString()))
                .thenReturn(suggestionId);

        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequest())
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
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectInvalidCoordinates() throws Exception {

        String requestBody = validRequest()
                .replace("31.500000", "100.000000");

        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }

    @Test
    void shouldRejectIncompleteCoordinates() throws Exception {

        String requestBody = validRequest()
                .replace(
                        "\"longitude\": 35.200000,",
                        "\"longitude\": null,"
                );

        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(suggestionService);
    }
}