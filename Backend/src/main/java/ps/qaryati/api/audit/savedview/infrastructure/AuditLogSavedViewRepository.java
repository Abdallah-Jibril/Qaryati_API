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
    /** Finds the owner's views in stable display order. */
    List<AuditLogSavedView> findAllByOwnerRevisorIdOrderByNameAscIdAsc(UUID ownerRevisorId);

    /** Checks if the owner already uses the name without regard to case. */
    boolean existsByOwnerRevisorIdAndNameIgnoreCase(UUID ownerRevisorId, String name);

    /** Checks for a name collision with the owner's other views. */
    boolean existsByOwnerRevisorIdAndNameIgnoreCaseAndIdNot(UUID ownerRevisorId, String name, UUID id);

    /** Locks an owned view for an update in the current transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AuditLogSavedView> findLockedByIdAndOwnerRevisorId(UUID id, UUID ownerRevisorId);

    /** Persists the view and checks database constraints before returning. */
    AuditLogSavedView saveAndFlush(AuditLogSavedView view);
}
