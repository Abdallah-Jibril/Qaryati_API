package ps.qaryati.api.security.authentication.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;

import java.util.Optional;
import java.util.UUID;

/** Persistence operations for password reset code records. */
public interface PasswordResetCodeRepository
        extends Repository<PasswordResetCode, UUID>
{
    /**
     * Saves the password reset code record.
     *
     * @param passwordResetCode the password reset code supplied to this operation
     * @return the resulting password reset code
     */
    PasswordResetCode save(PasswordResetCode passwordResetCode);

    /**
     * Finds the password reset code by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching password reset code if present
     */
    Optional<PasswordResetCode> findById(UUID id);

    /**
     * Finds password reset code records matching user ID.
     *
     * @param userId the target staff account ID
     * @return the matching password reset code if present
     */
    Optional<PasswordResetCode> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Flushes pending persistence changes to the database. */
    void flush();

    /**
     * Finds password reset code records matching user ID and status.
     *
     * @param userId the target staff account ID
     * @param status the status used for validation or filtering
     * @return the matching password reset code if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordResetCode> findByUserIdAndStatus(
            UUID userId,
            PasswordResetCodeStatus status
    );
}
