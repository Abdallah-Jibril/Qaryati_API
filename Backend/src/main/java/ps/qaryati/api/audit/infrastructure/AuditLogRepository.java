package ps.qaryati.api.audit.infrastructure;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.audit.domain.AuditLog;
import ps.qaryati.api.audit.domain.AuditLogEntry;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persists audit events and queries role-scoped history in a stable order. */
@Repository
@RequiredArgsConstructor
public class AuditLogRepository
{
    private static final String ID = "id";
    private static final String OCCURRED_AT = "occurredAt";

    private final EntityManager entityManager;
    /**
     * Persists an audit event in the active database transaction.
     *
     * @param log the log supplied to this operation
     */
    public void insert(AuditLog log) { entityManager.persist(log); }

    /**
     * Reads matching audit entries in reverse chronological order with a stable identifier tie-breaker.
     *
     * @param filters the criteria that restrict matching records
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    public Page<AuditLogEntry> findNewest(Specification<AuditLog> filters, Pageable pageable)
    {
        List<AuditLogEntry> content = findNewest(filters, Math.toIntExact(pageable.getOffset()), pageable.getPageSize());
        return PageableExecutionUtils.getPage(content, pageable, () -> count(filters));
    }

    /**
     * Reads matching audit entries in reverse chronological order with a stable identifier tie-breaker.
     *
     * @param filters the criteria that restrict matching records
     * @param offset the offset supplied to this operation
     * @param limit the limit supplied to this operation
     * @return the matching results in response order
     */
    public List<AuditLogEntry> findNewest(Specification<AuditLog> filters, int offset, int limit)
    {
        var criteria = entityManager.getCriteriaBuilder();
        var query = criteria.createQuery(AuditLogEntry.class);
        var log = query.from(AuditLog.class);
        query.select(criteria.construct(AuditLogEntry.class,
                log.get(ID), log.get(OCCURRED_AT), log.get("actorUserId"), log.get("actorType"),
                log.get("actorRole"), log.get("action"), log.get("outcome"), log.get("villageId"),
                log.get("entityType"), log.get("entityId")
        )).where(filters.toPredicate(log, query, criteria))
                .orderBy(criteria.desc(log.get(OCCURRED_AT)), criteria.desc(log.get(ID)));

        return entityManager.createQuery(query)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    /**
     * Counts audit records matching the supplied predicates.
     *
     * @param filters the criteria that restrict matching records
     * @return the computed numeric value
     */
    private long count(Specification<AuditLog> filters)
    {
        var criteria = entityManager.getCriteriaBuilder();
        var query = criteria.createQuery(Long.class);
        var log = query.from(AuditLog.class);
        query.select(criteria.count(log)).where(filters.toPredicate(log, query, criteria));
        return entityManager.createQuery(query).getSingleResult();
    }

    /**
     * Finds the latest successful matching event for the village.
     *
     * @param villageId the village ID
     * @param actions the actions included in this operation
     * @return the matching audit log if present
     */
    public Optional<AuditLog> findLatestVillageEvent(UUID villageId, Collection<String> actions)
    {
        var criteria = entityManager.getCriteriaBuilder();
        var query = criteria.createQuery(AuditLog.class);
        var log = query.from(AuditLog.class);
        query.select(log).where(
                criteria.equal(log.get("entityType"), "VILLAGE"),
                criteria.equal(log.get("entityId"), villageId),
                criteria.equal(log.get("outcome"), "SUCCESS"),
                log.get("action").in(actions)
        ).orderBy(criteria.desc(log.get(OCCURRED_AT)), criteria.desc(log.get(ID)));

        return Optional.ofNullable(entityManager.createQuery(query).setMaxResults(1).getSingleResultOrNull());
    }
}
