package ps.qaryati.api.revisor.reviewrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ResolveConflictRequest;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictResolutionType;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictStatus;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewConflictRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Resolves an open conflict for the assigned active review and audits it atomically. */
@Service
@RequiredArgsConstructor
public class ConflictResolutionService
{
    private static final String RESOLUTION_EVENT = "CONFLICT_RESOLVED";

    private final ReviewDecisionGuard decisions;
    private final ReviewConflictRepository conflicts;
    private final AuditLogWriter audit;

    /**
     * Locks the active review and conflict, records the first final resolution, and writes its audit event.
     *
     * @param revisorId the authenticated revisor
     * @param requestId the active review request
     * @param conflictId the conflict to resolve
     * @param command the exact cycle, resolution, and rationale
     * @param correlationId the trace ID attached to the audit event
     * @return the recorded resolution
     */
    @Transactional
    public Resolution resolve(UUID revisorId, UUID requestId, UUID conflictId,
                              ResolveConflictRequest command, String correlationId)
    {
        var review = decisions.lockAndVerify(revisorId, requestId, command.reviewCycleId());
        Set<UUID> reviewedChanges = review.content().changes().stream()
                .map(ContentChangeSnapshot::changeId).collect(Collectors.toSet());
        var conflict = conflicts.findLockedById(conflictId).orElseThrow(ReviewCycleException::conflictNotFound);
        if (conflict.getChangeIds().stream().noneMatch(reviewedChanges::contains))
            throw ReviewCycleException.conflictNotFound();
        ConflictStatus previousStatus = conflict.getStatus();
        if (!previousStatus.isOpen()) throw ReviewCycleException.conflictAlreadyResolved();

        Instant resolvedAt = Instant.now();
        conflict.resolve(command.resolutionType(), command.resolutionReason(), revisorId, resolvedAt);
        var result = new Resolution(command.reviewCycleId(), conflictId, conflict.getStatus(),
                conflict.getResolutionType(), conflict.getResolutionReason(), revisorId, resolvedAt);
        audit.write(new AuditContext(revisorId, StaffRole.REVISOR, review.request().getAssignedEditorId(),
                        review.request().getVillageId(), requestId, correlationId),
                new AuditEvent(RESOLUTION_EVENT, "CONFLICT_CASE", conflictId, RESOLUTION_EVENT),
                Map.of("status", previousStatus),
                Map.of("status", result.status(), "resolutionType", result.resolutionType(),
                        "resolutionReason", result.resolutionReason(), "resolvedBy", result.resolvedBy(),
                        "resolvedAt", result.resolvedAt()));
        return result;
    }

    /** Values returned by the API and included in the conflict-resolution audit event. */
    public record Resolution(UUID reviewCycleId, UUID conflictId, ConflictStatus status,
                             ConflictResolutionType resolutionType, String resolutionReason,
                             UUID resolvedBy, Instant resolvedAt) {}
}
