package ps.qaryati.api.security.authentication.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for staff user records. */
public interface StaffUserRepository extends Repository<StaffUser, UUID>
{
    /**
     * Finds staff user records matching email.
     *
     * @param email the email supplied to this operation
     * @return the matching staff user if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffUser> findByEmail(String email);

    /**
     * Finds the staff user by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching staff user if present
     */
    Optional<StaffUser> findById(UUID id);

    /**
     * Finds the staff user by ID and locks the row for a write.
     *
     * @param id the identifier of the requested record
     * @return the matching staff user if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StaffUser> findLockedById(UUID id);

    /**
     * Finds staff user records matching role.
     *
     * @param role the role supplied to this operation
     * @return the matching results in response order
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<StaffUser> findAllByRoleOrderById(StaffRole role);

    /**
     * Saves the staff user record.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the resulting staff user
     */
    StaffUser save(StaffUser staffUser);
}
