package ps.qaryati.api.reference.source.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.reference.source.api.dto.CreateSourceRequest;
import ps.qaryati.api.reference.source.api.dto.SourceDetailResponse;
import ps.qaryati.api.reference.source.api.dto.UpdateSourceRequest;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SourceCommandServiceTest
{
    @Mock
    private SourceRepository sourceRepository;

    private SourceCommandService sourceCommandService;

    @BeforeEach
    void setUp()
    {
        sourceCommandService = new SourceCommandService(sourceRepository);
    }

    @Test
    void shouldCreateSourceWhenNoDuplicateExists()
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceRepository.findAllByType(SourceType.BOOK)).thenReturn(List.of());
        when(sourceRepository.saveAndFlush(any(Source.class))).thenAnswer(invocation ->
                persisted(invocation.getArgument(0), sourceId));

        SourceDetailResponse response = sourceCommandService.createSource(createRequest());

        assertEquals(sourceId, response.id());
        assertEquals("Village history", response.title());
        assertNotNull(response.createdAt());
        assertNotNull(response.updatedAt());
        verify(sourceRepository).findAllByType(SourceType.BOOK);
        verify(sourceRepository).saveAndFlush(any(Source.class));
    }

    @Test
    void shouldRejectDuplicateCreateUsingBestEffortApplicationCheck()
    {
        // V1 has no unique constraint; this verifies the best-effort service check.
        when(sourceRepository.findAllByType(SourceType.BOOK)).thenReturn(List.of(
                source(UUID.randomUUID(), "Existing title", "https://EXAMPLE.com/book#one")
        ));
        CreateSourceRequest request = createRequest();

        assertThrows(
                DuplicateSourceException.class,
                () -> sourceCommandService.createSource(request)
        );

        verify(sourceRepository, never()).saveAndFlush(any(Source.class));
    }

    @Test
    void shouldUpdateSourceAndExcludeCurrentIdFromCandidates()
    {
        UUID sourceId = UUID.randomUUID();
        Source existing = source(sourceId, "Old title", null);
        when(sourceRepository.findById(sourceId)).thenReturn(Optional.of(existing));
        when(sourceRepository.findAllByTypeAndIdNot(SourceType.ARCHIVE, sourceId))
                .thenReturn(List.of());
        Instant currentUpdateTime = Instant.parse("2026-03-20T10:15:00Z");
        when(sourceRepository.saveAndFlush(existing)).thenAnswer(invocation ->
        {
            ReflectionTestUtils.setField(existing, "updatedAt", currentUpdateTime);
            return existing;
        });

        SourceDetailResponse response = sourceCommandService.updateSource(
                sourceId,
                updateRequest()
        );

        assertEquals("Updated archive", response.title());
        assertEquals(SourceType.ARCHIVE, response.type());
        assertEquals(currentUpdateTime, response.updatedAt());
        verify(sourceRepository).findAllByTypeAndIdNot(SourceType.ARCHIVE, sourceId);
        verify(sourceRepository).saveAndFlush(existing);
    }

    @Test
    void shouldRejectDuplicateUpdateWithoutMutatingCurrentSource()
    {
        UUID sourceId = UUID.randomUUID();
        Source existing = source(sourceId, "Old title", null);
        Source duplicate = new Source(new SourceDetails(
                SourceType.ARCHIVE,
                " updated   ARCHIVE ",
                AuthorityType.PERSONAL,
                "Local Historian",
                "Village Archive",
                2020,
                null,
                "Different notes"
        ));
        when(sourceRepository.findById(sourceId)).thenReturn(Optional.of(existing));
        when(sourceRepository.findAllByTypeAndIdNot(SourceType.ARCHIVE, sourceId))
                .thenReturn(List.of(duplicate));
        UpdateSourceRequest request = updateRequest();

        assertThrows(
                DuplicateSourceException.class,
                () -> sourceCommandService.updateSource(sourceId, request)
        );

        assertEquals("Old title", existing.getTitle());
        verify(sourceRepository, never()).saveAndFlush(any(Source.class));
    }

    @Test
    void shouldRejectUpdateWhenSourceDoesNotExist()
    {
        UUID sourceId = UUID.randomUUID();
        when(sourceRepository.findById(sourceId)).thenReturn(Optional.empty());
        UpdateSourceRequest request = updateRequest();

        assertThrows(
                SourceNotFoundException.class,
                () -> sourceCommandService.updateSource(sourceId, request)
        );

        verify(sourceRepository).findById(sourceId);
        verifyNoMoreInteractions(sourceRepository);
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
                "https://example.com/book#two",
                "Notes"
        );
    }

    private static UpdateSourceRequest updateRequest()
    {
        return new UpdateSourceRequest(
                SourceType.ARCHIVE,
                "Updated archive",
                AuthorityType.LOCAL_INSTITUTION,
                "Local Historian",
                "Village Archive",
                2020,
                null,
                "Updated notes"
        );
    }

    private static Source source(UUID id, String title, String url)
    {
        return persisted(
                new Source(new SourceDetails(
                        SourceType.BOOK,
                        title,
                        AuthorityType.COMMUNITY,
                        "Local Historian",
                        "Village Archive",
                        2024,
                        url,
                        "Notes"
                )),
                id
        );
    }

    private static Source persisted(Source source, UUID id)
    {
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
}
