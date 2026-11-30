package ps.qaryati.api.audit.savedview.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.audit.savedview.domain.AuditLogSavedView;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations scoped by the authenticated Revisor owner. */
public interface AuditLogSavedViewRepository extends Repository<AuditLogSavedView, UUID>
{
    List<AuditLogSavedView> findAllByOwnerRevisorIdOrderByNameAscIdAsc(UUID ownerRevisorId);

    boolean existsByOwnerRevisorIdAndNameIgnoreCase(UUID ownerRevisorId, String name);

    boolean existsByOwnerRevisorIdAndNameIgnoreCaseAndIdNot(UUID ownerRevisorId, String name, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AuditLogSavedView> findLockedByIdAndOwnerRevisorId(UUID id, UUID ownerRevisorId);

    AuditLogSavedView saveAndFlush(AuditLogSavedView view);
}
