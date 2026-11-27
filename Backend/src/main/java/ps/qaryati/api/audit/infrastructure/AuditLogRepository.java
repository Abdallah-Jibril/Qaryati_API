package ps.qaryati.api.audit.infrastructure;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.audit.domain.AuditLog;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class AuditLogRepository
{
    private final EntityManager entityManager;
    public void insert(AuditLog log) { entityManager.persist(log); }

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
        ).orderBy(criteria.desc(log.get("occurredAt")), criteria.desc(log.get("id")));

        return Optional.ofNullable(entityManager.createQuery(query).setMaxResults(1).getSingleResultOrNull());
    }
}
