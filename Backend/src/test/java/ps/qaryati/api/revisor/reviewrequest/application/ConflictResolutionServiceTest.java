package ps.qaryati.api.revisor.reviewrequest.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editor.villagedraft.domain.ReviewCycle;
import ps.qaryati.api.editor.villagedraft.domain.VillageContentRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ResolveConflictRequest;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictResolutionType;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictStatus;
import ps.qaryati.api.revisor.reviewrequest.domain.ReviewConflict;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewConflictRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConflictResolutionServiceTest
{
    @Mock ReviewDecisionGuard decisions;
    @Mock ReviewConflictRepository conflicts;
    @Mock AuditLogWriter audit;
    @Mock VillageContentRequest request;
    @Mock ReviewCycle cycle;
    @Mock ReviewConflict conflict;
    private ConflictResolutionService service;
    private UUID reviewer, requestId, cycleId, conflictId, changeId, villageId, editorId;

    @BeforeEach void setup()
    {
        service = new ConflictResolutionService(decisions, conflicts, audit);
        reviewer = UUID.randomUUID();
        requestId = UUID.randomUUID();
        cycleId = UUID.randomUUID();
        conflictId = UUID.randomUUID();
        changeId = UUID.randomUUID();
        villageId = UUID.randomUUID();
        editorId = UUID.randomUUID();
        var change = new ContentChangeSnapshot(changeId, "UPDATE", "VILLAGE", villageId,
                "englishName", null, null, "Reviewed", "village:name");
        var content = ContentSnapshot.versionOne(List.of(change));
        when(decisions.lockAndVerify(reviewer, requestId, cycleId))
                .thenReturn(new ReviewDecisionGuard.ActiveReview(request, cycle, content));
    }

    @Test void resolvesAssociatedOpenConflictAndWritesAuditInTheTransaction() throws NoSuchMethodException
    {
        var command = command(ConflictResolutionType.PREFER_STRONGER_EVIDENCE);
        when(conflicts.findLockedById(conflictId)).thenReturn(Optional.of(conflict));
        when(conflict.getChangeIds()).thenReturn(Set.of(changeId));
        when(conflict.getStatus()).thenReturn(ConflictStatus.CONFIRMED, ConflictStatus.RESOLVED);
        when(conflict.getResolutionType()).thenReturn(command.resolutionType());
        when(conflict.getResolutionReason()).thenReturn(command.resolutionReason());
        when(request.getVillageId()).thenReturn(villageId);
        when(request.getAssignedEditorId()).thenReturn(editorId);

        var result = service.resolve(reviewer, requestId, conflictId, command, "conflict-test");

        assertAll(
                () -> assertEquals(ConflictStatus.RESOLVED, result.status()),
                () -> assertEquals(command.resolutionType(), result.resolutionType()),
                () -> assertEquals(command.resolutionReason(), result.resolutionReason()),
                () -> assertEquals(reviewer, result.resolvedBy()));
        verify(conflict).resolve(eq(command.resolutionType()), eq(command.resolutionReason()), eq(reviewer), any(Instant.class));
        ArgumentCaptor<AuditContext> context = ArgumentCaptor.forClass(AuditContext.class);
        ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).write(context.capture(), event.capture(), any(), any());
        var transaction = ConflictResolutionService.class.getMethod("resolve", UUID.class, UUID.class,
                UUID.class, ResolveConflictRequest.class, String.class).getAnnotation(Transactional.class);
        assertAll(
                () -> assertEquals(reviewer, context.getValue().actorUserId()),
                () -> assertEquals(requestId, context.getValue().request()),
                () -> assertEquals("CONFLICT_RESOLVED", event.getValue().action()),
                () -> assertEquals("CONFLICT_CASE", event.getValue().entityType()),
                () -> assertEquals(conflictId, event.getValue().entityId()),
                () -> assertNotNull(transaction));
    }

    @Test void rejectsMissingUnrelatedAndAlreadyResolvedConflictsWithoutAudit()
    {
        var command = command(ConflictResolutionType.KEEP_BOTH_SOURCED_VALUES);
        when(conflicts.findLockedById(conflictId)).thenReturn(Optional.empty());
        assertEquals("QRY-REV-007", assertThrows(ReviewCycleException.class,
                () -> service.resolve(reviewer, requestId, conflictId, command, "test")).getCode());

        reset(conflicts);
        when(conflicts.findLockedById(conflictId)).thenReturn(Optional.of(conflict));
        when(conflict.getChangeIds()).thenReturn(Set.of(UUID.randomUUID()));
        assertEquals("QRY-REV-007", assertThrows(ReviewCycleException.class,
                () -> service.resolve(reviewer, requestId, conflictId, command, "test")).getCode());

        when(conflict.getChangeIds()).thenReturn(Set.of(changeId));
        when(conflict.getStatus()).thenReturn(ConflictStatus.RESOLVED);
        assertEquals("QRY-REV-008", assertThrows(ReviewCycleException.class,
                () -> service.resolve(reviewer, requestId, conflictId, command, "test")).getCode());
        verifyNoInteractions(audit);
        verify(conflict, never()).resolve(any(), any(), any(), any());
    }

    @Test void assignmentAndSnapshotFailuresStopBeforeTheConflictLock()
    {
        var forbidden = ReviewCycleException.forbidden();
        when(decisions.lockAndVerify(reviewer, requestId, cycleId)).thenThrow(forbidden);
        var resolutionCommand = command(ConflictResolutionType.NOT_A_CONFLICT);

        var failure = assertThrows(ReviewCycleException.class,
                () -> service.resolve(reviewer, requestId, conflictId, resolutionCommand, "test"));

        assertSame(forbidden, failure);
        verifyNoInteractions(conflicts, audit);
    }

    private ResolveConflictRequest command(ConflictResolutionType type)
    {
        return new ResolveConflictRequest(cycleId, type, "The cited records establish the selected resolution.");
    }
}
