package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.*;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.domain.EvidenceStatus;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import ps.qaryati.api.reference.source.infrastructure.CitationAssessmentHistoryRepository;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewSnapshotService;
import ps.qaryati.api.editor.resubmission.api.dto.ResubmissionResponse;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import java.time.Instant;
import java.util.*;

/** Submits editor drafts in one transaction with a review snapshot and an audit event. */
@Service
@RequiredArgsConstructor
@Transactional
public class VillageSubmissionService
{
    private static final String NEW_VILLAGE = "NEW_VILLAGE";
    private static final String REJECTED = "REJECTED";
    private static final String NOT_REJECTED = "QRY-EDT-NOT-REJECTED";
    private final VillageContentRequestRepository requests;
    private final ContentChangeRepository changes;
    private final SourceCitationRepository citations;
    private final SourceRepository sources;
    private final StaffUserRepository staffUsers;
    private final SubmissionSnapshotBuilder snapshotBuilder;
    private final ReviewSnapshotService snapshots;
    private final SubmissionReviewCycleWriter cycles;
    private final VillageTargetReader targets;
    private final SubmissionCompletenessValidator completeness;
    private final VillageDraftMapper mapper;
    private final AuditLogWriter audit;
    private final ReviewCycleRepository reviewCycles;
    private final CitationAssessmentHistoryRepository assessmentHistory;

    /** Submits a draft that proposes changes to a published village. */
    public VillageSubmissionResponse submit(UUID editor, UUID draftId, long expectedVersion,
                                            UUID revisorId, String correlation)
    {
        return submit(editor, draftId, expectedVersion, revisorId, correlation, "UPDATE_VILLAGE", false);
    }

    /** Submits an editor's assigned draft for a new village. */
    public VillageSubmissionResponse submitAssignedNewVillage(UUID editor, UUID draftId, long expectedVersion,
                                                               UUID revisorId, String correlation)
    {
        return submit(editor, draftId, expectedVersion, revisorId, correlation, NEW_VILLAGE, false);
    }

    public ResubmissionResponse resubmit(UUID editor, UUID requestId, long expectedVersion,
                                         UUID revisorId, String correlation)
    {
        VillageContentRequest request = requests.findLockedById(requestId)
                .orElseThrow(DraftException::notFound);
        if (!editor.equals(request.getAssignedEditorId())) throw DraftException.notFound();
        if (!REJECTED.equals(request.getStatus()))
            throw DraftException.conflict(NOT_REJECTED);
        ReviewCycle previous = reviewCycles.findLockedByRequestIdAndCycleNumber(
                requestId, request.getCurrentReviewCycle())
                .filter(cycle -> REJECTED.equals(cycle.getStatus()))
                .orElseThrow(() -> DraftException.conflict(NOT_REJECTED));
        if (!assessmentHistory.canReplaceCurrentAssessments(requestId, previous.getCycleNumber()))
            throw DraftException.conflict("QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION");
        assessmentHistory.resetCurrentAssessments(requestId);
        VillageSubmissionResponse submitted = submit(editor, requestId, expectedVersion, revisorId,
                correlation, request.getType(), true);
        return new ResubmissionResponse(requestId, submitted.status(),
                request.getCurrentReviewCycle() + 1, submitted.version(), submitted.submittedAt());
    }

    /** Checks ownership, draft version, completeness, and reviewer eligibility before freezing the review cycle. */
    private VillageSubmissionResponse submit(UUID editor, UUID draftId, long expectedVersion,
                                             UUID revisorId, String correlation, String type, boolean resubmission)
    {
        VillageContentRequest draft = requests.findByIdAndAssignedEditorId(draftId, editor)
                .orElseThrow(DraftException::notFound);
        if ("PENDING_REVIEW".equals(draft.getStatus()))
            throw DraftException.conflict("QRY-EDT-ALREADY-SUBMITTED");
        requireDraftType(draft, type, resubmission);
        if (draft.getVersion() != expectedVersion)
            throw DraftException.conflict("QRY-EDT-STALE-VERSION");
        requireTargetStatus(draft, type);
        List<ContentChange> proposal = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(draftId);
        List<SourceCitation> references = proposal.isEmpty() ? List.of() :
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(proposal.stream().map(ContentChange::getId).toList());
        completeness.validate(draft.getVillageId(), proposal, references);
        if (resubmission && references.stream().anyMatch(c -> c.getEvidenceStatus() != EvidenceStatus.PENDING))
            throw DraftException.conflict("QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION");
        StaffUser revisor = staffUsers.findLockedById(revisorId)
                .filter(user -> user.getRole() == StaffRole.REVISOR && user.isActive() && !user.isLocked())
                .orElseThrow(() -> DraftException.invalid("revisorId", "An active, unlocked Revisor is required."));
        var sourceIds = references.stream().map(SourceCitation::getSourceId).collect(java.util.stream.Collectors.toSet());
        var frozen = snapshots.prepare(snapshotBuilder.content(proposal),
                snapshotBuilder.sources(references, sources.findAllById(sourceIds)));
        if (resubmission)
        {
            ReviewCycle previous = reviewCycles.findByRequestIdAndCycleNumber(draftId, draft.getCurrentReviewCycle())
                    .filter(cycle -> REJECTED.equals(cycle.getStatus()))
                    .orElseThrow(() -> DraftException.conflict(NOT_REJECTED));
            if (frozen.snapshotHash().equals(previous.getSnapshotHash()))
                throw DraftException.invalid("changes", "A correction is required before resubmission.");
        }
        VillageDraftResponse before = mapper.draft(draft, proposal, references);
        Instant submittedAt = Instant.now();
        int claimed = resubmission
                ? requests.resubmit(draftId, editor, expectedVersion, submittedAt)
                : requests.submit(draftId, editor, expectedVersion, submittedAt, type);
        if (claimed != 1)
            throw DraftException.conflict("QRY-EDT-STALE-VERSION");
        VillageContentRequest submitted = requests.findByIdAndAssignedEditorId(draftId, editor)
                .orElseThrow(DraftException::notFound);
        cycles.create(draftId, revisor.getId(), submitted.getCurrentReviewCycle(), submittedAt, frozen);
        VillageSubmissionResponse response = new VillageSubmissionResponse(draftId,
                submitted.getStatus(), submitted.getVersion(), submitted.getSubmittedAt());
        audit.write(new AuditContext(editor, submitted.getVillageId(), draftId, correlation),
                new AuditEvent("CONTENT_REQUEST_SUBMITTED", "VILLAGE_CONTENT_REQUEST", draftId, "SUBMITTED"),
                before, mapper.draft(submitted, proposal, references));
        return response;
    }

    private void requireDraftType(VillageContentRequest draft, String type, boolean resubmission)
    {
        if (!resubmission)
        {
            if (NEW_VILLAGE.equals(type)) VillageDraftService.requireAssignedNewVillage(draft);
            else VillageDraftQueryService.requireDraft(draft);
        }
    }

    private void requireTargetStatus(VillageContentRequest draft, String type)
    {
        if (NEW_VILLAGE.equals(type)) targets.requireAssignedDraftVillage(draft.getVillageId());
        else targets.requireEditableVillage(draft.getVillageId());
    }
}
