package ps.qaryati.api.admin.staffuser.infrastructure;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.Optional;
import java.util.UUID;

/** Persistence operations for staff user search records. */
public interface StaffUserSearchRepository
        extends Repository<StaffUser, UUID>,
        JpaSpecificationExecutor<StaffUser>
{
    /** Counts staff accounts with the given administrative status. */
    long countByAccountStatus(AccountStatus accountStatus);

    /**
     * Finds the staff user search by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching staff user if present
     */
    Optional<StaffUser> findById(UUID id);

    /**
     * Checks whether a staff user search record matches the given email.
     *
     * @param email the email supplied to this operation
     * @return whether the stated condition holds
     */
    boolean existsByEmail(String email);

    /**
     * Saves the staff user search record.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the resulting staff user
     */
    StaffUser save(StaffUser staffUser);
}
