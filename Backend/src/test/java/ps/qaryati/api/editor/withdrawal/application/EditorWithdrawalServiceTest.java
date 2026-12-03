package ps.qaryati.api.editor.withdrawal.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.editor.withdrawal.infrastructure.WithdrawalRepository;
import ps.qaryati.api.reference.source.infrastructure.CitationAssessmentHistoryRepository;

import java.util.Optional;
import java.util.UUID;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EditorWithdrawalServiceTest
{
    private final WithdrawalRepository repository = mock(WithdrawalRepository.class);
    private final AuditLogWriter audit = mock(AuditLogWriter.class);
    private final CitationAssessmentHistoryRepository history = mock(CitationAssessmentHistoryRepository.class);
    private final EditorWithdrawalService service = new EditorWithdrawalService(repository, audit, history);
    private final UUID owner = UUID.randomUUID();
    private final UUID request = UUID.randomUUID();
    private final UUID village = UUID.randomUUID();
    private final UUID cycleId = UUID.randomUUID();

    @BeforeEach void resetMocks()
    {
        reset(repository, audit, history);
        when(history.canReplaceCurrentAssessments(any(), anyInt())).thenReturn(true);
    }

    private void submission(UUID editor, String status, long version, int cycleNumber)
    {
        when(repository.lockSubmission(request)).thenReturn(Optional.of(new WithdrawalRepository.Submission(
                request, village, editor, "UPDATE_VILLAGE", status, version, cycleNumber)));
    }

    @Test void withdrawsPendingCycleAndAuditsReason()
    {
        submission(owner, "PENDING_REVIEW", 4, 2);
        when(repository.lockCycle(request, 2)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, null)));
        when(repository.withdrawSubmission(any())).thenReturn(1);
        when(repository.withdrawCycle(eq(cycleId), any())).thenReturn(1);

        var result = service.withdraw(owner, request, "Wrong source", 4, "test-correlation");

        assertEquals(request, result.submissionId());
        assertEquals("DRAFT", result.status());
        assertEquals(5, result.version());
        assertEquals(cycleId, result.reviewCycleId());
        assertEquals("GET", result._links().get("draft").method());
        verify(audit).write(any(AuditContext.class), argThat((AuditEvent event) ->
                "CONTENT_REQUEST_WITHDRAWN".equals(event.action())), any(), any());
    }

    @Test void hidesOtherOwnersAndMissingRequests()
    {
        assertEquals(404, failure(4).getStatus().value());
        submission(UUID.randomUUID(), "PENDING_REVIEW", 4, 1);
        assertEquals(404, failure(4).getStatus().value());
        verify(repository, never()).lockCycle(any(), anyInt());
    }

    @Test void rejectsStaleVersionAndIneligibleStates()
    {
        submission(owner, "PENDING_REVIEW", 4, 1);
        assertEquals("QRY-EDT-STALE-VERSION", failure(3).getCode());
        for (String status : new String[]{"DRAFT", "REJECTED", "APPROVED", "WITHDRAWN", "CLOSED"})
        {
            submission(owner, status, 4, 1);
            assertEquals("QRY-EDT-CANNOT-WITHDRAW", failure(4).getCode());
        }
        submission(owner, "PENDING_REVIEW", 4, 0);
        assertEquals("QRY-EDT-CANNOT-WITHDRAW", failure(4).getCode());
        verifyNoInteractions(audit);
    }

    @Test void rejectsDecidedOrMissingCyclesAndFailedClaims()
    {
        submission(owner, "PENDING_REVIEW", 4, 1);
        assertEquals(409, failure(4).getStatus().value());
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "REJECTED", "REJECTED", java.time.Instant.now())));
        assertEquals(409, failure(4).getStatus().value());
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", "REJECTED", null)));
        assertEquals(409, failure(4).getStatus().value());
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, java.time.Instant.now())));
        assertEquals(409, failure(4).getStatus().value());
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, null)));
        assertEquals(409, failure(4).getStatus().value());
        when(repository.withdrawSubmission(any())).thenReturn(1);
        assertEquals(409, failure(4).getStatus().value());
        verifyNoInteractions(audit);
    }

    @Test void refusesWithdrawalWhenLegacyAssessmentCannotBePreserved()
    {
        submission(owner, "PENDING_REVIEW", 4, 1);
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, null)));
        when(history.canReplaceCurrentAssessments(request, 1)).thenReturn(false);

        assertEquals("QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION", failure(4).getCode());
        verify(history, never()).resetCurrentAssessments(any());
        verify(repository, never()).withdrawSubmission(any());
        verifyNoInteractions(audit);
    }

    @Test void unrelatedIntegrityFailuresAreNotMappedToDuplicateDraft()
    {
        submission(owner, "PENDING_REVIEW", 4, 1);
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, null)));
        for (var unrelated : java.util.List.of(
                new DataIntegrityViolationException("other constraint", new SQLException("other constraint", "23505")),
                new DataIntegrityViolationException("wrong state", new SQLException(
                        "uq_content_requests_editor_village_draft", "23503")),
                new DataIntegrityViolationException("missing SQL detail", new SQLException(null, "23505")),
                new DataIntegrityViolationException("no SQL cause")))
        {
            doThrow(unrelated).when(repository).withdrawSubmission(any());
            assertSame(unrelated, assertThrows(DataIntegrityViolationException.class, () ->
                    service.withdraw(owner, request, "Reason", 4, "edt09-test")));
        }
        verifyNoInteractions(audit);
    }

    @Test void newVillageWithdrawalPointsToAssignedDraft()
    {
        when(repository.lockSubmission(request)).thenReturn(Optional.of(new WithdrawalRepository.Submission(
                request, village, owner, "NEW_VILLAGE", "PENDING_REVIEW", 4, 1)));
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, null)));
        when(repository.withdrawSubmission(any())).thenReturn(1);
        when(repository.withdrawCycle(eq(cycleId), any())).thenReturn(1);
        var result = service.withdraw(owner, request, "Reason", 4, "edt09-test");
        assertEquals("/api/v1/editor/new-village-assignments/" + request,
                result._links().get("draft").href());
    }

    @Test void returnsAssignmentLinkForNewVillageAndPreservesUnexpectedDatabaseErrors()
    {
        when(repository.lockSubmission(request)).thenReturn(Optional.of(new WithdrawalRepository.Submission(
                request, village, owner, "NEW_VILLAGE", "PENDING_REVIEW", 4, 1)));
        when(repository.lockCycle(request, 1)).thenReturn(Optional.of(new WithdrawalRepository.Cycle(
                cycleId, "IN_REVIEW", null, null)));
        when(repository.withdrawSubmission(any())).thenReturn(1);
        when(repository.withdrawCycle(eq(cycleId), any())).thenReturn(1);
        var result = service.withdraw(owner, request, "Wrong source", 4, "test-correlation");
        assertEquals("/api/v1/editor/new-village-assignments/" + request, result._links().get("draft").href());

        var databaseFailure = new DataIntegrityViolationException("Other constraint");
        when(repository.withdrawSubmission(any())).thenThrow(databaseFailure);
        assertSame(databaseFailure, assertThrows(DataIntegrityViolationException.class,
                () -> service.withdraw(owner, request, "Wrong source", 4, "test-correlation")));
    }

    private DraftException failure(long version)
    {
        return assertThrows(DraftException.class, () ->
                service.withdraw(owner, request, "Wrong source", version, "test-correlation"));
    }
}
