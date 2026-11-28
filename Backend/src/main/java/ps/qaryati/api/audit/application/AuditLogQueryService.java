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

@Service
public class AuditLogQueryService
{
    public static final int MAX_EXPORT_ROWS = 10000;

    private final AuditLogRepository auditLogs;

    public AuditLogQueryService(AuditLogRepository auditLogs)
    {
        this.auditLogs = auditLogs;
    }

    @Transactional(readOnly = true)
    public Page<AuditLogEntry> list(UUID userId, StaffRole callerRole, AuditLogSearchRequest request, Pageable pageable)
    {
        UUID actorId = permittedActor(userId, callerRole, request);
        return auditLogs.findNewest(filters(request, actorId), pageable);
    }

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
