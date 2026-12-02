package ps.qaryati.api.editor.resubmission.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.editor.villagedraft.application.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;
import ps.qaryati.api.reference.source.infrastructure.CitationAssessmentHistoryRepository;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService.ReviewSnapshotBundle;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Business checks around resubmitting the same request and adding a review cycle. */
@ExtendWith(MockitoExtension.class)
class ResubmissionServiceTest
{
    @Mock VillageContentRequestRepository requests;
    @Mock ContentChangeRepository changes;
    @Mock SourceCitationRepository citations;
    @Mock SourceRepository sources;
    @Mock StaffUserRepository staffUsers;
    @Mock SubmissionSnapshotBuilder snapshotBuilder;
    @Mock ReviewSnapshotService snapshots;
    @Mock SubmissionReviewCycleWriter cycles;
    @Mock VillageTargetReader targets;
    @Mock SubmissionCompletenessValidator completeness;
    @Mock VillageDraftMapper mapper;
    @Mock AuditLogWriter audit;
    @Mock ReviewCycleRepository reviewCycles;
    @Mock CitationAssessmentHistoryRepository assessmentHistory;
    @InjectMocks VillageSubmissionService service;

    private final UUID editor = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();
    private final UUID villageId = UUID.randomUUID();
    private final UUID revisorId = UUID.randomUUID();
    private VillageContentRequest rejected;

    @BeforeEach void setUp()
    {
        rejected = mock(VillageContentRequest.class);
    }

    private void rejectedRequest()
    {
        when(requests.findLockedById(requestId)).thenReturn(Optional.of(rejected));
        when(requests.findByIdAndAssignedEditorId(requestId, editor)).thenReturn(Optional.of(rejected));
        when(rejected.getAssignedEditorId()).thenReturn(editor);
        when(rejected.getStatus()).thenReturn("REJECTED");
        when(rejected.getType()).thenReturn("UPDATE_VILLAGE");
        when(rejected.getVersion()).thenReturn(3L);
        when(rejected.getVillageId()).thenReturn(villageId);
        when(rejected.getCurrentReviewCycle()).thenReturn(1);
        ReviewCycle cycle = mock(ReviewCycle.class);
        when(cycle.getStatus()).thenReturn("REJECTED");
        when(cycle.getCycleNumber()).thenReturn(1);
        when(reviewCycles.findLockedByRequestIdAndCycleNumber(requestId, 1)).thenReturn(Optional.of(cycle));
        when(assessmentHistory.canReplaceCurrentAssessments(requestId, 1)).thenReturn(true);
    }

    private StaffUser validProposal(String previousHash)
    {
        when(changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId)).thenReturn(List.of());
        StaffUser revisor = activeRevisor();
        when(staffUsers.findLockedById(revisorId)).thenReturn(Optional.of(revisor));
        when(snapshots.prepare(any(), any())).thenReturn(new ReviewSnapshotBundle("{}", "{}", "new-hash"));
        ReviewCycle previous = mock(ReviewCycle.class);
        when(previous.getStatus()).thenReturn("REJECTED");
        when(previous.getSnapshotHash()).thenReturn(previousHash);
        when(reviewCycles.findByRequestIdAndCycleNumber(requestId, 1)).thenReturn(Optional.of(previous));
        return revisor;
    }

    private StaffUser activeRevisor()
    {
        StaffUser user = mock(StaffUser.class);
        when(user.getRole()).thenReturn(StaffRole.REVISOR);
        when(user.isActive()).thenReturn(true);
        when(user.isLocked()).thenReturn(false);
        return user;
    }

    @Test void resubmitsOriginalRequestIntoNextCycle()
    {
        rejectedRequest();
        StaffUser revisor = validProposal("old-hash");
        when(revisor.getId()).thenReturn(revisorId);
        when(requests.resubmit(eq(requestId), eq(editor), eq(3L), any(Instant.class))).thenReturn(1);
        VillageContentRequest submitted = mock(VillageContentRequest.class);
        when(submitted.getCurrentReviewCycle()).thenReturn(2);
        when(submitted.getStatus()).thenReturn("PENDING_REVIEW");
        when(submitted.getVersion()).thenReturn(4L);
        when(submitted.getSubmittedAt()).thenReturn(Instant.parse("2026-12-01T10:00:00Z"));
        when(submitted.getVillageId()).thenReturn(villageId);
        when(requests.findByIdAndAssignedEditorId(requestId, editor))
                .thenReturn(Optional.of(rejected), Optional.of(submitted));

        var result = service.resubmit(editor, requestId, 3L, revisorId, "trace");

        assertEquals(requestId, result.submissionId());
        assertEquals("PENDING_REVIEW", result.status());
        assertEquals(2, result.revision());
        assertEquals(4L, result.version());
        verify(cycles).create(eq(requestId), eq(revisorId), eq(2), any(Instant.class), any());
        verify(assessmentHistory).resetCurrentAssessments(requestId);
        verify(audit).write(any(), any(), any(), any());
    }

    @Test void requiresActualCorrectionBeforeResubmitting()
    {
        rejectedRequest();
        validProposal("new-hash");
        DraftException error = assertThrows(DraftException.class,
                () -> service.resubmit(editor, requestId, 3L, revisorId, "trace"));
        assertEquals(400, error.getStatus().value());
        verify(requests, never()).resubmit(any(), any(), anyLong(), any());
        verifyNoInteractions(cycles, audit);
    }

    @Test void hidesOtherEditorsRequest()
    {
        when(requests.findLockedById(requestId)).thenReturn(Optional.of(rejected));
        when(rejected.getAssignedEditorId()).thenReturn(UUID.randomUUID());
        DraftException error = assertThrows(DraftException.class,
                () -> service.resubmit(editor, requestId, 3L, revisorId, "trace"));
        assertEquals(404, error.getStatus().value());
        verifyNoInteractions(cycles, audit);
    }

    @Test void refusesWrongStateAndStaleVersion()
    {
        when(requests.findLockedById(requestId)).thenReturn(Optional.of(rejected));
        when(rejected.getAssignedEditorId()).thenReturn(editor);
        when(rejected.getStatus()).thenReturn("PENDING_REVIEW");
        assertEquals(409, assertThrows(DraftException.class,
                () -> service.resubmit(editor, requestId, 3L, revisorId, "trace")).getStatus().value());
        reset(rejected);
        when(rejected.getAssignedEditorId()).thenReturn(editor);
        when(rejected.getStatus()).thenReturn("REJECTED");
        when(rejected.getType()).thenReturn("UPDATE_VILLAGE");
        when(rejected.getCurrentReviewCycle()).thenReturn(1);
        when(rejected.getVersion()).thenReturn(4L);
        ReviewCycle cycle = mock(ReviewCycle.class);
        when(cycle.getStatus()).thenReturn("REJECTED");
        when(cycle.getCycleNumber()).thenReturn(1);
        when(reviewCycles.findLockedByRequestIdAndCycleNumber(requestId, 1)).thenReturn(Optional.of(cycle));
        when(assessmentHistory.canReplaceCurrentAssessments(requestId, 1)).thenReturn(true);
        when(requests.findByIdAndAssignedEditorId(requestId, editor)).thenReturn(Optional.of(rejected));
        assertEquals(409, assertThrows(DraftException.class,
                () -> service.resubmit(editor, requestId, 3L, revisorId, "trace")).getStatus().value());
        verifyNoInteractions(cycles, audit);
    }

    @Test void rejectsConcurrentVersionClaimFailureWithoutCycleOrAudit()
    {
        rejectedRequest();
        validProposal("old-hash");
        when(requests.resubmit(eq(requestId), eq(editor), eq(3L), any(Instant.class))).thenReturn(0);
        assertEquals(409, assertThrows(DraftException.class,
                () -> service.resubmit(editor, requestId, 3L, revisorId, "trace")).getStatus().value());
        verifyNoInteractions(cycles, audit);
    }
}
