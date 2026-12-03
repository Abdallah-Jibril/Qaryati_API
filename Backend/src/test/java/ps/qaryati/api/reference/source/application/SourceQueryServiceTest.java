package ps.qaryati.api.reference.source.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.SourceSummaryResponse;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceDetails;
import ps.qaryati.api.reference.source.domain.SourceType;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SourceQueryServiceTest
{
    @Mock
    private SourceRepository sourceRepository;

    private SourceQueryService sourceQueryService;

    @BeforeEach
    void setUp()
    {
        sourceQueryService = new SourceQueryService(sourceRepository);
    }

    @Test
    void shouldReturnMappedSourcesInRepositoryOrder()
    {
        Source archive = source(UUID.randomUUID(), "Archive record");
        Source book = source(UUID.randomUUID(), "Village history");
        when(sourceRepository.findAllByOrderByTitleAsc())
                .thenReturn(List.of(archive, book));

        List<SourceSummaryResponse> result = sourceQueryService.listSources();

        assertEquals(
                List.of(
                        summaryResponse(archive),
                        summaryResponse(book)
                ),
                result
        );
        verify(sourceRepository).findAllByOrderByTitleAsc();
    }

    @Test
    void shouldReturnSourceDetailById()
    {
        UUID sourceId = UUID.randomUUID();
        Source source = source(sourceId, "Village history");
        when(sourceRepository.findById(sourceId)).thenReturn(Optional.of(source));

        SourceDetailResponse result = sourceQueryService.getSource(sourceId);

        assertEquals(
                new SourceDetailResponse(
                        sourceId,
                        SourceType.BOOK,
                        "Village history",
                        AuthorityType.LOCAL_INSTITUTION,
                        "Local Historian",
                        "Village Archive",
                        2024,
                        "https://example.com/source",
                        "Historical reference",
                        Instant.parse("2026-01-10T08:30:00Z"),
                        Instant.parse("2026-02-15T12:45:00Z")
                ),
                result
        );
        verify(sourceRepository).findById(sourceId);
    }

    @Test
    void shouldThrowWhenSourceDoesNotExist()
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceRepository.findById(sourceId)).thenReturn(Optional.empty());

        assertThrows(
                SourceNotFoundException.class,
                () -> sourceQueryService.getSource(sourceId)
        );
        verify(sourceRepository).findById(sourceId);
    }

    private static Source source(UUID id, String title)
    {
        Source source = new Source(new SourceDetails(
                SourceType.BOOK,
                title,
                AuthorityType.LOCAL_INSTITUTION,
                "Local Historian",
                "Village Archive",
                2024,
                "https://example.com/source",
                "Historical reference"
        ));
        ReflectionTestUtils.setField(source, "id", id);
        ReflectionTestUtils.setField(
                source,
                "createdAt",
                Instant.parse("2026-01-10T08:30:00Z")
        );
        ReflectionTestUtils.setField(
                source,
                "updatedAt",
                Instant.parse("2026-02-15T12:45:00Z")
        );
        return source;
    }

    private static SourceSummaryResponse summaryResponse(Source source)
    {
        return new SourceSummaryResponse(
                source.getId(),
                source.getType(),
                source.getTitle(),
                source.getAuthorityType(),
                source.getAuthor(),
                source.getPublisher(),
                source.getPublicationYear()
        );
    }
}
