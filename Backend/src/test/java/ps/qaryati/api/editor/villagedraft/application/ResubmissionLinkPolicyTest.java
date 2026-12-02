package ps.qaryati.api.editor.villagedraft.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ps.qaryati.api.editor.villagedraft.api.dto.EligibleRevisorResponse;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.infrastructure.*;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ResubmissionLinkPolicyTest
{
    private final UUID owner = UUID.randomUUID(), requestId = UUID.randomUUID(), villageId = UUID.randomUUID();
    private final VillageContentRequestRepository requests = mock(VillageContentRequestRepository.class);
    private final ReviewCycleRepository cycles = mock(ReviewCycleRepository.class);
    private final ContentChangeRepository changes = mock(ContentChangeRepository.class);
    private final SourceCitationRepository citations = mock(SourceCitationRepository.class);
    private final CitationAssessmentHistoryRepository history = mock(CitationAssessmentHistoryRepository.class);
    private final SubmissionCompletenessValidator completeness = mock(SubmissionCompletenessValidator.class);
    private final SubmissionSnapshotBuilder builder = mock(SubmissionSnapshotBuilder.class);
    private final ReviewSnapshotService snapshots = mock(ReviewSnapshotService.class);
    private final SourceRepository sources = mock(SourceRepository.class);
    private final EligibleRevisorQueryService revisors = mock(EligibleRevisorQueryService.class);
    private final VillageRepository villages = mock(VillageRepository.class);
    private final ResubmissionLinkPolicy policy = new ResubmissionLinkPolicy(requests, cycles, changes,
            citations, history, completeness, builder, snapshots, sources, revisors, villages);

    private void eligibleState(String type)
    {
        var request = mock(VillageContentRequest.class);
        when(requests.findByIdAndAssignedEditorId(requestId, owner)).thenReturn(Optional.of(request));
        when(request.getVersion()).thenReturn(3L);
        when(request.getStatus()).thenReturn("REJECTED");
        when(request.getType()).thenReturn(type);
        when(request.getVillageId()).thenReturn(villageId);
        when(request.getCurrentReviewCycle()).thenReturn(1);
        var village = mock(Village.class);
        when(villages.findById(villageId)).thenReturn(Optional.of(village));
        when(village.getStatus()).thenReturn("NEW_VILLAGE".equals(type) ? "DRAFT" : "PUBLISHED");
        var cycle = mock(ReviewCycle.class);
        when(cycles.findByRequestIdAndCycleNumber(requestId, 1)).thenReturn(Optional.of(cycle));
        when(cycle.getStatus()).thenReturn("REJECTED");
        when(cycle.getCycleNumber()).thenReturn(1);
        when(cycle.getSnapshotHash()).thenReturn("old");
        when(revisors.list()).thenReturn(List.of(new EligibleRevisorResponse(UUID.randomUUID(), "Revisor")));
        when(history.canReplaceCurrentAssessments(requestId, 1)).thenReturn(true);
        var change = mock(ContentChange.class);
        when(change.getId()).thenReturn(UUID.randomUUID());
        when(changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId)).thenReturn(List.of(change));
        when(citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(anyList())).thenReturn(List.<SourceCitation>of());
        when(snapshots.prepare(any(), any())).thenReturn(new ReviewSnapshotService.ReviewSnapshotBundle("{}", "{}", "corrected"));
    }

    @ParameterizedTest @ValueSource(strings = {"UPDATE_VILLAGE", "NEW_VILLAGE"})
    void correctedOwnedRequestWithReviewHistoryAndRevisorIsEligible(String type)
    {
        eligibleState(type);
        assertTrue(policy.eligible(owner, requestId, 3));
    }

    @Test void wrongOwnerAndStaleVersionDoNotAdvertiseResubmit()
    {
        assertFalse(policy.eligible(owner, requestId, 3));
        eligibleState("UPDATE_VILLAGE");
        assertFalse(policy.eligible(owner, requestId, 2));
    }

    @Test void unchangedProposalIncompleteCitationsAndMissingHistoryAreIneligible()
    {
        eligibleState("UPDATE_VILLAGE");
        when(snapshots.prepare(any(), any())).thenReturn(new ReviewSnapshotService.ReviewSnapshotBundle("{}", "{}", "old"));
        assertFalse(policy.eligible(owner, requestId, 3));
        when(history.canReplaceCurrentAssessments(requestId, 1)).thenReturn(false);
        assertFalse(policy.eligible(owner, requestId, 3));
        when(history.canReplaceCurrentAssessments(requestId, 1)).thenReturn(true);
        doThrow(DraftException.invalid("changes", "Incomplete citations"))
                .when(completeness).validate(any(), anyList(), anyList());
        assertFalse(policy.eligible(owner, requestId, 3));
    }

    @Test void noEligibleRevisorOrWrongStateIsIneligible()
    {
        eligibleState("NEW_VILLAGE");
        when(revisors.list()).thenReturn(List.of());
        assertFalse(policy.eligible(owner, requestId, 3));
        var request = requests.findByIdAndAssignedEditorId(requestId, owner).orElseThrow();
        when(request.getStatus()).thenReturn("PENDING_REVIEW");
        assertFalse(policy.eligible(owner, requestId, 3));
    }
}
