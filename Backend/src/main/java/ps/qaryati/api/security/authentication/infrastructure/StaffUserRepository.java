package ps.qaryati.api.security.authentication.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffUserRepository extends Repository<StaffUser, UUID>
{
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffUser> findByEmail(String email);

    Optional<StaffUser> findById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffUser> findLockedById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<StaffUser> findAllByRoleOrderById(StaffRole role);

    StaffUser save(StaffUser staffUser);
}
