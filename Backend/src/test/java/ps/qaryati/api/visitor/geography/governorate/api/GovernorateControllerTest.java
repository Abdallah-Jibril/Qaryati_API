package ps.qaryati.api.visitor.geography.governorate.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.application.GovernorateQueryService;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GovernorateControllerTest
{
    private static final String ENDPOINT =
            "/api/v1/geography/governorates";

    private GovernorateQueryService governorateQueryService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        governorateQueryService = mock(GovernorateQueryService.class);

        mockMvc = MockMvcBuilders
                .standaloneSetup(new GovernorateController(governorateQueryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void shouldReturnGovernoratesWithTwoHundredStatus() throws Exception
    {
        UUID id = UUID.randomUUID();
        GovernorateSummaryResponse governorate =
                new GovernorateSummaryResponse(id, "NBS", "نابلس", "Nablus");

        when(governorateQueryService.listGovernorates())
                .thenReturn(List.of(governorate));

        mockMvc.perform(
                        get(ENDPOINT)
                                .header(CorrelationIdFilter.HEADER_NAME, "test-request-123")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME,
                        "test-request-123"
                ))
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].code").value("NBS"))
                .andExpect(jsonPath("$[0]._links.villages.href").value("/api/v1/geography/villages?governorateId=" + id))
                .andExpect(jsonPath("$[0].arabicName").value("نابلس"))
                .andExpect(jsonPath("$[0].englishName").value("Nablus"))
                .andExpect(jsonPath("$[0].createdAt").doesNotExist())
                .andExpect(jsonPath("$[0].updatedAt").doesNotExist());
    }

    @Test
    void shouldReturnEmptyArrayWhenNoGovernoratesExist() throws Exception
    {
        when(governorateQueryService.listGovernorates())
                .thenReturn(List.of());

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"))
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME));
    }

    @Test
    void shouldReturnServiceUnavailableProblemWhenDatabaseIsUnavailable() throws Exception
    {
        when(governorateQueryService.listGovernorates())
                .thenThrow(new DataAccessResourceFailureException("database unavailable"));

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME))
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/service-unavailable"
                ))
                .andExpect(jsonPath("$.title").value("Service Unavailable"))
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.detail").value(
                        "The requested service is temporarily unavailable."
                ))
                .andExpect(jsonPath("$.errorCode").value("QRY-SVC-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void shouldReturnInternalServerProblemForUnexpectedFailure() throws Exception
    {
        when(governorateQueryService.listGovernorates())
                .thenThrow(new IllegalStateException("unexpected failure"));

        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME))
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/internal-server-error"
                ))
                .andExpect(jsonPath("$.title").value("Internal Server Error"))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value(
                        "An unexpected error occurred while processing the request."
                ))
                .andExpect(jsonPath("$.errorCode").value("QRY-SYS-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }
}
