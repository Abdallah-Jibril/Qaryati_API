package ps.qaryati.api.administration.staffuser.infrastructure;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.Optional;
import java.util.UUID;

public interface StaffUserSearchRepository
        extends Repository<StaffUser, UUID>,
        JpaSpecificationExecutor<StaffUser>
{
    Optional<StaffUser> findById(UUID id);

    boolean existsByEmail(String email);

    StaffUser save(StaffUser staffUser);
}