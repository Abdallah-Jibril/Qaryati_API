package ps.qaryati.api.administration.alert.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.alert.domain.SystemAlert;

import java.util.Optional;
import java.util.UUID;

/** Persistence operations for system alert records. */
public interface SystemAlertRepository extends Repository<SystemAlert, UUID>, JpaSpecificationExecutor<SystemAlert>
{
    /**
     * Finds all for the system alert operation.
     *
     * @param specification the specification supplied to this operation
     * @param pageable the page bounds and ordering
     * @return the requested page and its pagination totals
     */
    @Override
    @EntityGraph(attributePaths = "target")
    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    Page<SystemAlert> findAll(Specification<SystemAlert> specification, Pageable pageable);

    /**
     * Finds the system alert by ID and locks the row for a write.
     *
     * @param id the identifier of the requested record
     * @return the matching system alert if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SystemAlert> findLockedById(UUID id);

    /**
     * Counts system alert records with the given status.
     *
     * @param status the status used for validation or filtering
     * @return the computed numeric value
     */
    long countByStatus(SystemAlert.Status status);

    /**
     * Saves the system alert record.
     *
     * @param alert the alert supplied to this operation
     * @return the resulting system alert
     */
    SystemAlert save(SystemAlert alert);
}
