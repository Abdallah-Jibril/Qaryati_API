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

public interface SystemAlertRepository extends Repository<SystemAlert, UUID>, JpaSpecificationExecutor<SystemAlert>
{
    @Override
    @EntityGraph(attributePaths = "target")
    @Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
    Page<SystemAlert> findAll(Specification<SystemAlert> specification, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SystemAlert> findLockedById(UUID id);

    long countByStatus(SystemAlert.Status status);

    SystemAlert save(SystemAlert alert);
}
