package ps.qaryati.api.reference.source.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.application.SourceNotFoundException;
import ps.qaryati.api.reference.source.application.SourceQueryService;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SourceControllerTest
{
    private static final String ENDPOINT = "/api/v1/reference/sources";

    private SourceQueryService sourceQueryService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        sourceQueryService = mock(SourceQueryService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new SourceController(sourceQueryService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new CorrelationIdFilter())
                .build();
    }

    @Test
    void shouldReturnOrderedSourceSummaries() throws Exception
    {
        UUID archiveId = UUID.randomUUID();
        UUID bookId = UUID.randomUUID();
        when(sourceQueryService.listSources()).thenReturn(List.of(
                new SourceSummaryResponse(
                        archiveId,
                        SourceType.ARCHIVE,
                        "Archive record",
                        AuthorityType.LOCAL_INSTITUTION,
                        "Local Historian",
                        "Village Archive",
                        1980
                ),
                new SourceSummaryResponse(
                        bookId,
                        SourceType.BOOK,
                        "Village history",
                        AuthorityType.COMMUNITY,
                        null,
                        null,
                        2024
                )
        ));

        mockMvc.perform(
                        get(ENDPOINT)
                                .header(CorrelationIdFilter.HEADER_NAME, "source-list-test")
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(
                        CorrelationIdFilter.HEADER_NAME,
                        "source-list-test"
                ))
                .andExpect(jsonPath("$[0].id").value(archiveId.toString()))
                .andExpect(jsonPath("$[0].type").value("ARCHIVE"))
                .andExpect(jsonPath("$[0].title").value("Archive record"))
                .andExpect(jsonPath("$[0].authorityType").value("LOCAL_INSTITUTION"))
                .andExpect(jsonPath("$[0].author").value("Local Historian"))
                .andExpect(jsonPath("$[0].publisher").value("Village Archive"))
                .andExpect(jsonPath("$[0].publicationYear").value(1980))
                .andExpect(jsonPath("$[0].url").doesNotExist())
                .andExpect(jsonPath("$[0].notes").doesNotExist())
                .andExpect(jsonPath("$[1].id").value(bookId.toString()))
                .andExpect(jsonPath("$[1].title").value("Village history"));

        verify(sourceQueryService).listSources();
    }

    @Test
    void shouldReturnSourceDetail() throws Exception
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceQueryService.getSource(sourceId)).thenReturn(
                new SourceDetailResponse(
                        sourceId,
                        SourceType.BOOK,
                        "Village history",
                        AuthorityType.COMMUNITY,
                        "Local Historian",
                        "Village Archive",
                        2024,
                        "https://example.com/source",
                        "Historical reference",
                        Instant.parse("2026-01-10T08:30:00Z"),
                        Instant.parse("2026-02-15T12:45:00Z")
                )
        );

        mockMvc.perform(get(ENDPOINT + "/" + sourceId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME))
                .andExpect(jsonPath("$.id").value(sourceId.toString()))
                .andExpect(jsonPath("$.type").value("BOOK"))
                .andExpect(jsonPath("$.title").value("Village history"))
                .andExpect(jsonPath("$.authorityType").value("COMMUNITY"))
                .andExpect(jsonPath("$.author").value("Local Historian"))
                .andExpect(jsonPath("$.publisher").value("Village Archive"))
                .andExpect(jsonPath("$.publicationYear").value(2024))
                .andExpect(jsonPath("$.url").value("https://example.com/source"))
                .andExpect(jsonPath("$.notes").value("Historical reference"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-10T08:30:00Z"))
                .andExpect(jsonPath("$.updatedAt").value("2026-02-15T12:45:00Z"));

        verify(sourceQueryService).getSource(sourceId);
    }

    @Test
    void shouldReturnNotFoundProblemWhenSourceIsMissing() throws Exception
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceQueryService.getSource(sourceId))
                .thenThrow(new SourceNotFoundException());

        mockMvc.perform(get(ENDPOINT + "/" + sourceId))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().exists(CorrelationIdFilter.HEADER_NAME))
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/source-not-found"
                ))
                .andExpect(jsonPath("$.title").value("Not Found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Source not found."))
                .andExpect(jsonPath("$.errorCode").value("QRY-REF-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT + "/" + sourceId));

        verify(sourceQueryService).getSource(sourceId);
    }
}
