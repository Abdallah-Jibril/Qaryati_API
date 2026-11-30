package ps.qaryati.api.audit.savedview.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import ps.qaryati.api.audit.savedview.api.dto.AuditLogSavedViewFilters;
import ps.qaryati.api.audit.savedview.api.dto.SaveAuditLogViewRequest;
import ps.qaryati.api.audit.savedview.domain.AuditLogSavedView;
import ps.qaryati.api.audit.savedview.infrastructure.AuditLogSavedViewRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditLogSavedViewServiceTest
{
    @Mock AuditLogSavedViewRepository repository;
    private AuditLogSavedViewService service;
    private UUID owner, viewId, villageId;
    private SaveAuditLogViewRequest request;

    @BeforeEach void setup()
    {
        service = new AuditLogSavedViewService(repository);
        owner = UUID.randomUUID();
        viewId = UUID.randomUUID();
        villageId = UUID.randomUUID();
        request = new SaveAuditLogViewRequest("My reviews",
                new AuditLogSavedViewFilters("REVIEW_APPROVED", villageId,
                        Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-12-31T23:59:59Z")));
    }

    @Test void createsAndListsOnlyTheAuthenticatedRevisorsViews()
    {
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var created = service.create(owner, request);
        var entity = new AuditLogSavedView(owner, "Second view", null, null, null, null);
        when(repository.findAllByOwnerRevisorIdOrderByNameAscIdAsc(owner)).thenReturn(List.of(entity));
        var listed = service.list(owner);

        assertAll(
                () -> assertEquals(request.name(), created.name()),
                () -> assertEquals(request.filters(), created.filters()),
                () -> assertEquals(1, listed.content().size()),
                () -> assertEquals("Second view", listed.content().getFirst().name()));
        verify(repository).existsByOwnerRevisorIdAndNameIgnoreCase(owner, request.name());
        verify(repository).findAllByOwnerRevisorIdOrderByNameAscIdAsc(owner);
    }

    @Test void rejectsDuplicateNamesIncludingTheDatabaseRace()
    {
        when(repository.existsByOwnerRevisorIdAndNameIgnoreCase(owner, request.name())).thenReturn(true);
        assertEquals("QRY-AUD-003", assertThrows(AuditLogSavedViewException.class,
                () -> service.create(owner, request)).getCode());

        reset(repository);
        when(repository.saveAndFlush(any())).thenThrow(DataIntegrityViolationException.class);
        assertEquals("QRY-AUD-003", assertThrows(AuditLogSavedViewException.class,
                () -> service.create(owner, request)).getCode());
    }

    @Test void updatesOnlyAnOwnedViewAndRejectsMissingOrForeignIds()
    {
        var view = new AuditLogSavedView(owner, "Old name", null, null, null, null);
        when(repository.findLockedByIdAndOwnerRevisorId(viewId, owner)).thenReturn(Optional.of(view));
        when(repository.saveAndFlush(view)).thenReturn(view);

        var updated = service.update(owner, viewId, request);

        assertAll(
                () -> assertEquals(request.name(), updated.name()),
                () -> assertEquals(request.filters(), updated.filters()));
        verify(repository).existsByOwnerRevisorIdAndNameIgnoreCaseAndIdNot(owner, request.name(), viewId);

        UUID foreignId = UUID.randomUUID();
        assertEquals("QRY-AUD-002", assertThrows(AuditLogSavedViewException.class,
                () -> service.update(owner, foreignId, request)).getCode());
    }
}
