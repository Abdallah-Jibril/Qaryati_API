package ps.qaryati.api.audit.application;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.api.dto.AuditLogSearchRequest;
import ps.qaryati.api.audit.domain.AuditLog;
import ps.qaryati.api.audit.domain.AuditLogEntry;
import ps.qaryati.api.audit.infrastructure.AuditLogRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Applies the authenticated staff member's visibility scope to audit filters before reading or exporting records. */
@Service
public class AuditLogQueryService
{
    public static final int MAX_EXPORT_ROWS = 10000;

    private final AuditLogRepository auditLogs;

    /**
     * Creates an audit log query service with its required collaborators or values.
     *
     * @param auditLogs the audit log repository used by this component
     */
    public AuditLogQueryService(AuditLogRepository auditLogs)
    {
        this.auditLogs = auditLogs;
    }

    /**
     * Lists matching audit log records for the request.
     *
     * @param userId the target staff account ID
     * @param callerRole the caller role supplied to this operation
     * @param request the request values validated before applying the operation
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    @Transactional(readOnly = true)
    public Page<AuditLogEntry> list(UUID userId, StaffRole callerRole, AuditLogSearchRequest request, Pageable pageable)
    {
        UUID actorId = permittedActor(userId, callerRole, request);
        return auditLogs.findNewest(filters(request, actorId), pageable);
    }

    /**
     * Reads the applicable audit records up to the export size limit.
     *
     * @param userId the target staff account ID
     * @param callerRole the caller role supplied to this operation
     * @param request the request values validated before applying the operation
     * @return the matching results in response order
     */
    @Transactional(readOnly = true)
    public List<AuditLogEntry> export(UUID userId, StaffRole callerRole, AuditLogSearchRequest request)
    {
        UUID actorId = permittedActor(userId, callerRole, request);
        List<AuditLogEntry> entries = auditLogs.findNewest(filters(request, actorId), 0, MAX_EXPORT_ROWS + 1);
        if (entries.size() > MAX_EXPORT_ROWS)
        {
            throw new AuditLogExportTooLargeException(MAX_EXPORT_ROWS);
        }
        return entries;
    }

    /**
     * Resolves an audit actor filter within the staff member’s allowed visibility.
     *
     * @param userId the target staff account ID
     * @param callerRole the caller role supplied to this operation
     * @param request the request values validated before applying the operation
     * @return the identifier of the selected or created record
     */
    private UUID permittedActor(UUID userId, StaffRole callerRole, AuditLogSearchRequest request)
    {
        if (callerRole == StaffRole.ADMIN)
        {
            return request.actorId();
        }
        if (request.role() != null || (request.actorId() != null && !request.actorId().equals(userId)))
        {
            throw new AccessDeniedException("The requested audit filter is restricted to administrators.");
        }
        return userId;
    }

    /**
     * Combines requested search filters with the staff member’s actor scope.
     *
     * @param request the request values validated before applying the operation
     * @param actorId the staff member whose action is recorded
     * @return the resulting specification
     */
    private Specification<AuditLog> filters(AuditLogSearchRequest request, UUID actorId)
    {
        return (log, query, criteria) ->
        {
            List<Predicate> predicates = new ArrayList<>();
            Optional.ofNullable(actorId).ifPresent(id ->
                    predicates.add(criteria.equal(log.get("actorUserId"), id)));
            Optional.ofNullable(request.role()).ifPresent(role ->
                    predicates.add(criteria.equal(log.get("actorRole"), role.name())));
            Optional.ofNullable(request.action()).ifPresent(action ->
                    predicates.add(criteria.equal(log.get("action"), action)));
            Optional.ofNullable(request.villageId()).ifPresent(village ->
                    predicates.add(criteria.equal(log.get("villageId"), village)));
            Optional.ofNullable(request.from()).ifPresent(from ->
                    predicates.add(criteria.greaterThanOrEqualTo(log.get("occurredAt"), from)));
            Optional.ofNullable(request.to()).ifPresent(to ->
                    predicates.add(criteria.lessThanOrEqualTo(log.get("occurredAt"), to)));
            return criteria.and(predicates.toArray(Predicate[]::new));
        };
    }
}
