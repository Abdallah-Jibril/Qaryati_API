package ps.qaryati.api.revisor.reviewrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.revisor.reviewrequest.api.dto.RejectReviewRequest;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Records a revisor's rejection and keeps the submitted revision available for history. */
@Service
@RequiredArgsConstructor
public class ReviewRejectionService
{
    private static final String REJECTION_EVENT = "REVIEW_REJECTED";

    private final ReviewDecisionGuard decisions;
    private final StaffUserRepository staffUsers;
    private final AuditLogWriter audit;

    /**
     * Rejects the assigned cycle and records its reason, editor count, and audit event atomically.
     *
     * @param revisorId the authenticated revisor
     * @param requestId the original content request
     * @param rejection the current cycle ID and required explanation
     * @param correlationId the trace ID attached to the audit event
     * @return the recorded rejection
     */
    @Transactional
    public Rejection reject(UUID revisorId, UUID requestId, RejectReviewRequest rejection, String correlationId)
    {
        var review = decisions.lockAndVerify(revisorId, requestId, rejection.reviewCycleId());
        var request = review.request();
        var cycle = review.cycle();
        var result = new Rejection(cycle.getId(), revisorId, Instant.now(), rejection.reviewComment());
        request.recordRejection();
        cycle.recordRejection(result.reviewComment(), result.decidedAt());

        UUID editorId = request.getAssignedEditorId();
        if (editorId != null)
            staffUsers.findLockedById(editorId).filter(user -> user.getRole() == StaffRole.EDITOR)
                    .ifPresent(StaffUser::recordRejectedSubmission);
        audit.write(new AuditContext(revisorId, StaffRole.REVISOR, editorId, request.getVillageId(),
                        requestId, correlationId),
                new AuditEvent(REJECTION_EVENT, "REVIEW_CYCLE", cycle.getId(), REJECTION_EVENT),
                Map.of("status", ReviewDecisionGuard.PENDING),
                Map.of("status", request.getStatus(), "review", result, "reviewComment", result.reviewComment()));
        return result;
    }

    /**
     * The rejection values returned to the client and saved with the audit event.
     *
     * @param cycleId the rejected cycle
     * @param reviewerId the assigned revisor
     * @param decidedAt the time the cycle was rejected
     * @param reviewComment the explanation for rejection
     */
    public record Rejection(UUID cycleId, UUID reviewerId, Instant decidedAt, String reviewComment) {}
}
