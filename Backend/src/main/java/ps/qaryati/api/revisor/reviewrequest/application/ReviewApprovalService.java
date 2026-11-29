package ps.qaryati.api.revisor.reviewrequest.application;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editor.villagedraft.domain.ContentChange;
import ps.qaryati.api.editor.villagedraft.infrastructure.ContentChangeRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.ReviewCycleRepository;
import ps.qaryati.api.editor.villagedraft.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ApproveReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewContentRepository;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewCycleQueryRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/** Applies a verified review and records the decision in the same transaction. */
@Service
@RequiredArgsConstructor
public class ReviewApprovalService
{
    private static final String PENDING = "PENDING_REVIEW";
    private static final String APPROVAL_EVENT = "REVIEW_APPROVED";

    private final VillageContentRequestRepository requests;
    private final ReviewCycleRepository cycles;
    private final ReviewCycleQueryRepository queries;
    private final ReviewSnapshotService snapshots;
    private final VillageRepository villages;
    private final ContentChangeRepository changes;
    private final ReviewContentRepository content;
    private final AuditLogWriter audit;
    private final EntityManager entities;

    /**
     * Locks the current request and assigned cycle, applies its changes, and records approval.
     *
     * @param revisorId the authenticated revisor
     * @param requestId the content request ID
     * @param approval the reviewed cycle ID and optional comment
     * @param correlationId the trace ID attached to the audit event
     * @return the resulting approval
     */
    @Transactional
    public Approval approve(UUID revisorId, UUID requestId, ApproveReviewRequest approval, String correlationId)
    {
        var request = requests.findLockedById(requestId).orElseThrow(ReviewCycleException::notFound);
        var cycle = cycles.findLockedByRequestIdAndCycleNumber(requestId, request.getCurrentReviewCycle())
                .orElseThrow(ReviewCycleException::inactive);
        if (!revisorId.equals(cycle.getReviewerId())) throw ReviewCycleException.forbidden();
        if (!approval.reviewCycleId().equals(cycle.getId()) || !PENDING.equals(request.getStatus())
                || !"IN_REVIEW".equals(cycle.getStatus()))
            throw ReviewCycleException.inactive();

        var row = queries.findCurrent(requestId).orElseThrow(ReviewCycleException::inactive);
        var reviewed = snapshots.verify(row.contentJson(), row.sourceJson(), row.snapshotHash()).content().changes();
        var pending = changes.findAllByRequestIdOrderByCreatedAtAscIdAsc(requestId).stream()
                .filter(change -> change.getAppliedAt() == null).toList();
        var changeIds = reviewed.stream().map(ContentChangeSnapshot::changeId).collect(Collectors.toSet());
        var pendingIds = pending.stream().map(ContentChange::getId).collect(Collectors.toSet());
        if (reviewed.size() != changeIds.size() || !changeIds.equals(pendingIds))
            throw ReviewCycleException.contentConflict();

        UUID villageId = request.getVillageId();
        var village = villages.findLockedById(villageId).orElseThrow(ReviewCycleException::contentConflict);
        boolean newVillage = "NEW_VILLAGE".equals(request.getType());
        validateVillage(village, newVillage, reviewed.size());
        if (content.hasUnresolvedConflict(changeIds)) throw ReviewCycleException.unresolvedConflict();

        Instant when = Instant.now();
        try
        {
            content.apply(villageId, reviewed, when);
        }
        catch (DataIntegrityViolationException _)
        {
            throw ReviewCycleException.contentConflict();
        }
        if (newVillage)
        {
            // Snapshot changes may have updated village fields through a bulk write.
            entities.refresh(village);
            village.updateAdministrativeStatus(Village.AdministrativeStatus.PUBLISHED);
        }
        pending.forEach(change -> change.markApplied(when));
        request.recordApproval(when);
        cycle.recordApproval(approval.reviewComment(), when);
        var result = new Approval(cycle.getId(), villageId, revisorId, when, reviewed.size());
        audit.write(new AuditContext(revisorId, StaffRole.REVISOR, request.getAssignedEditorId(),
                        villageId, requestId, correlationId),
                new AuditEvent(APPROVAL_EVENT, "REVIEW_CYCLE", cycle.getId(), APPROVAL_EVENT),
                Map.of("status", PENDING),
                Map.of("status", request.getStatus(), "review", result,
                        "reviewComment", approval.reviewComment() == null ? "" : approval.reviewComment()));
        return result;
    }

    /**
     * Checks that the village can receive the submitted changes.
     *
     * @param village the locked catalog record
     * @param newVillage whether the approval publishes a new village
     * @param changeCount the number of submitted changes
     */
    private static void validateVillage(Village village, boolean newVillage, int changeCount)
    {
        String status = village.getStatus();
        if (newVillage)
        {
            if (!"DRAFT".equals(status) && !PENDING.equals(status)) throw ReviewCycleException.contentConflict();
        }
        else if (!"PUBLISHED".equals(status) || changeCount == 0)
        {
            throw ReviewCycleException.contentConflict();
        }
    }

    /**
     * Information shared by the API confirmation and the audit event.
     *
     * @param cycleId the approved review cycle
     * @param villageId the published village
     * @param reviewerId the assigned revisor
     * @param decidedAt when the review was approved
     * @param appliedChanges the number of applied changes
     */
    public record Approval(UUID cycleId, UUID villageId, UUID reviewerId, Instant decidedAt, int appliedChanges) {}
}
