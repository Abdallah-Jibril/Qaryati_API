package ps.qaryati.api.reference.source.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import ps.qaryati.api.reference.source.api.dto.CreateSourceRequest;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.api.dto.UpdateSourceRequest;
import ps.qaryati.api.reference.source.application.DuplicateSourceException;
import ps.qaryati.api.reference.source.application.SourceCommandService;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SourceControllerTest
{
    private static final String ENDPOINT = "/api/v1/reference/sources";

    private SourceQueryService sourceQueryService;
    private SourceCommandService sourceCommandService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp()
    {
        sourceQueryService = mock(SourceQueryService.class);
        sourceCommandService = mock(SourceCommandService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders
                .standaloneSetup(new SourceController(
                        sourceQueryService,
                        sourceCommandService
                ))
                .setValidator(validator)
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
                .andExpect(header().string("Link", "<" + ENDPOINT + ">; rel=\"self\""))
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
                .andExpect(jsonPath("$[0]._links.self.href").value(ENDPOINT + "/" + archiveId))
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
                .andExpect(jsonPath("$._links.sources.href").value(ENDPOINT))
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

    @Test
    void shouldCreateSourceAndReturnLocationHeader() throws Exception
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceCommandService.createSource(createRequest()))
                .thenReturn(detailResponse(sourceId, "Village history"));

        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validCreateRequest())
                )
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string(
                        "Location",
                        ENDPOINT + "/" + sourceId
                ))
                .andExpect(jsonPath("$.id").value(sourceId.toString()))
                .andExpect(jsonPath("$.title").value("Village history"));

        verify(sourceCommandService).createSource(createRequest());
    }

    @Test
    void shouldUpdateSource() throws Exception
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceCommandService.updateSource(sourceId, updateRequest()))
                .thenReturn(detailResponse(sourceId, "Updated history"));

        mockMvc.perform(
                        put(ENDPOINT + "/" + sourceId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validUpdateRequest())
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(sourceId.toString()))
                .andExpect(jsonPath("$.title").value("Updated history"));

        verify(sourceCommandService).updateSource(sourceId, updateRequest());
    }

    @Test
    void shouldReturnConflictProblemForDuplicateCreate() throws Exception
    {
        when(sourceCommandService.createSource(createRequest()))
                .thenThrow(new DuplicateSourceException());

        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validCreateRequest())
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/duplicate-source"
                ))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").value("Source already exists."))
                .andExpect(jsonPath("$.errorCode").value("QRY-REF-002"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT));
    }

    @Test
    void shouldReturnConflictProblemForDuplicateUpdate() throws Exception
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceCommandService.updateSource(sourceId, updateRequest()))
                .thenThrow(new DuplicateSourceException());

        mockMvc.perform(
                        put(ENDPOINT + "/" + sourceId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validUpdateRequest())
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("QRY-REF-002"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT + "/" + sourceId));
    }

    @Test
    void shouldReturnValidationProblemForInvalidCreateRequest() throws Exception
    {
        mockMvc.perform(
                        post(ENDPOINT)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "title": " ",
                                          "publicationYear": 999,
                                          "url": "not a url"
                                        }
                                        """)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/validation-error"
                ))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT))
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());

        verifyNoInteractions(sourceCommandService);
    }

    @Test
    void shouldReturnNotFoundProblemWhenUpdateTargetIsMissing() throws Exception
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceCommandService.updateSource(sourceId, updateRequest()))
                .thenThrow(new SourceNotFoundException());

        mockMvc.perform(
                        put(ENDPOINT + "/" + sourceId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validUpdateRequest())
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(
                        "https://api.qaryati.ps/problems/source-not-found"
                ))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("QRY-REF-001"))
                .andExpect(jsonPath("$.instance").value(ENDPOINT + "/" + sourceId));
    }

    private static CreateSourceRequest createRequest()
    {
        return new CreateSourceRequest(
                SourceType.BOOK,
                "Village history",
                AuthorityType.COMMUNITY,
                "Local Historian",
                "Village Archive",
                2024,
                "https://example.com/source",
                "Historical reference"
        );
    }

    private static UpdateSourceRequest updateRequest()
    {
        return new UpdateSourceRequest(
                SourceType.BOOK,
                "Updated history",
                AuthorityType.COMMUNITY,
                "Local Historian",
                "Village Archive",
                2024,
                "https://example.com/source",
                "Historical reference"
        );
    }

    private static SourceDetailResponse detailResponse(UUID id, String title)
    {
        return new SourceDetailResponse(
                id,
                SourceType.BOOK,
                title,
                AuthorityType.COMMUNITY,
                "Local Historian",
                "Village Archive",
                2024,
                "https://example.com/source",
                "Historical reference",
                Instant.parse("2026-01-10T08:30:00Z"),
                Instant.parse("2026-02-15T12:45:00Z")
        );
    }

    private static String validCreateRequest()
    {
        return """
                {
                  "type": "BOOK",
                  "title": "Village history",
                  "authorityType": "COMMUNITY",
                  "author": "Local Historian",
                  "publisher": "Village Archive",
                  "publicationYear": 2024,
                  "url": "https://example.com/source",
                  "notes": "Historical reference"
                }
                """;
    }

    private static String validUpdateRequest()
    {
        return """
                {
                  "type": "BOOK",
                  "title": "Updated history",
                  "authorityType": "COMMUNITY",
                  "author": "Local Historian",
                  "publisher": "Village Archive",
                  "publicationYear": 2024,
                  "url": "https://example.com/source",
                  "notes": "Historical reference"
                }
                """;
    }
}
