package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editor.villagedraft.domain.ContentChange;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.infrastructure.*;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.util.List;
import java.util.UUID;

/** Read-only preflight for advertising the existing resubmission operation. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ResubmissionLinkPolicy
{
    private final VillageContentRequestRepository requests;
    private final ReviewCycleRepository cycles;
    private final ContentChangeRepository changes;
    private final SourceCitationRepository citations;
    private final CitationAssessmentHistoryRepository history;
    private final SubmissionCompletenessValidator completeness;
    private final SubmissionSnapshotBuilder snapshotBuilder;
    private final ReviewSnapshotService snapshots;
    private final SourceRepository sources;
    private final EligibleRevisorQueryService revisors;
    private final VillageRepository villages;

    /**
     * Checks whether an owned rejected draft has a valid correction and can advertise resubmission.
     * The command validates the current version and selected reviewer again when the action is used.
     *
     * @param owner authenticated editor that owns the request
     * @param requestId content request to inspect
     * @param version draft version returned to the caller
     * @return whether the draft detail can include the resubmit and revisors links
     */
    public boolean eligible(UUID owner, UUID requestId, long version)
    {
        var request = requests.findByIdAndAssignedEditorId(requestId, owner).orElse(null);
        if (request == null || request.getVersion() != version || !"REJECTED".equals(request.getStatus()))
            return false;
        String targetStatus = "NEW_VILLAGE".equals(request.getType()) ? "DRAFT" : "PUBLISHED";
        if (!("NEW_VILLAGE".equals(request.getType()) || "UPDATE_VILLAGE".equals(request.getType()))
                || villages.findById(request.getVillageId())
                        .filter(village -> targetStatus.equals(village.getStatus())).isEmpty())
            return false;
        var cycle = cycles.findByRequestIdAndCycleNumber(requestId, request.getCurrentReviewCycle())
                .filter(current -> "REJECTED".equals(current.getStatus())).orElse(null);
        if (cycle == null || revisors.list().isEmpty() || !history.canReplaceCurrentAssessments(requestId, cycle.getCycleNumber()))
            return false;
        try
        {
            var proposal = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId);
            List<SourceCitation> references = proposal.isEmpty() ? List.of() :
                    citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(
                            proposal.stream().map(ContentChange::getId).toList());
            completeness.validate(request.getVillageId(), proposal, references);
            var sourceIds = references.stream().map(SourceCitation::getSourceId).collect(java.util.stream.Collectors.toSet());
            var frozen = snapshots.prepare(snapshotBuilder.content(proposal),
                    snapshotBuilder.sources(references, sources.findAllById(sourceIds)));
            return !frozen.snapshotHash().equals(cycle.getSnapshotHash());
        }
        catch (DraftException | IllegalArgumentException exception)
        {
            return false;
        }
    }
}
