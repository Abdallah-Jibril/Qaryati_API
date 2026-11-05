package ps.qaryati.api.audit.infrastructure;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import ps.qaryati.api.audit.domain.AuditLog;

@Repository
@RequiredArgsConstructor
public class AuditLogRepository
{
    private final EntityManager entityManager;
    public void insert(AuditLog log) { entityManager.persist(log); }
}
