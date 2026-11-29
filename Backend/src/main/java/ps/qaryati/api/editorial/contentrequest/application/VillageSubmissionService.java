package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.*;
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.editorial.contentrequest.infrastructure.*;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;
import ps.qaryati.api.reference.source.infrastructure.SourceCitationRepository;
import ps.qaryati.api.review.reviewcycle.application.ReviewSnapshotService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class VillageSubmissionService
{
    private static final String NEW_VILLAGE = "NEW_VILLAGE";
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

    public VillageSubmissionResponse submit(UUID editor, UUID draftId, long expectedVersion,
                                            UUID revisorId, String correlation)
    {
        return submit(editor, draftId, expectedVersion, revisorId, correlation, "UPDATE_VILLAGE");
    }

    public VillageSubmissionResponse submitAssignedNewVillage(UUID editor, UUID draftId, long expectedVersion,
                                                               UUID revisorId, String correlation)
    {
        return submit(editor, draftId, expectedVersion, revisorId, correlation, NEW_VILLAGE);
    }

    private VillageSubmissionResponse submit(UUID editor, UUID draftId, long expectedVersion,
                                             UUID revisorId, String correlation, String type)
    {
        VillageContentRequest draft = requests.findByIdAndAssignedEditorId(draftId, editor)
                .orElseThrow(DraftException::notFound);
        if ("PENDING_REVIEW".equals(draft.getStatus()))
            throw DraftException.conflict("QRY-EDT-ALREADY-SUBMITTED");
        if (NEW_VILLAGE.equals(type)) VillageDraftService.requireAssignedNewVillage(draft);
        else VillageDraftQueryService.requireDraft(draft);
        if (draft.getVersion() != expectedVersion)
            throw DraftException.conflict("QRY-EDT-STALE-VERSION");
        if (NEW_VILLAGE.equals(type)) targets.requireAssignedDraftVillage(draft.getVillageId());
        else targets.requireEditableVillage(draft.getVillageId());
        List<ContentChange> proposal = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(draftId);
        List<SourceCitation> references = proposal.isEmpty() ? List.of() :
                citations.findAllByContentChangeIdInOrderByCreatedAtAscIdAsc(proposal.stream().map(ContentChange::getId).toList());
        completeness.validate(draft.getVillageId(), proposal, references);
        StaffUser revisor = staffUsers.findLockedById(revisorId)
                .filter(user -> user.getRole() == StaffRole.REVISOR && user.isActive() && !user.isLocked())
                .orElseThrow(() -> DraftException.invalid("revisorId", "An active, unlocked Revisor is required."));
        var sourceIds = references.stream().map(SourceCitation::getSourceId).collect(java.util.stream.Collectors.toSet());
        var frozen = snapshots.prepare(snapshotBuilder.content(proposal),
                snapshotBuilder.sources(references, sources.findAllById(sourceIds)));
        VillageDraftResponse before = mapper.draft(draft, proposal, references);
        Instant submittedAt = Instant.now();
        if (requests.submit(draftId, editor, expectedVersion, submittedAt, type) != 1)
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
}
