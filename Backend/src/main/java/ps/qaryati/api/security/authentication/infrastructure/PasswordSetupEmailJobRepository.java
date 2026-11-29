package ps.qaryati.api.security.authentication.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJob;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJobStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Persistence operations for password setup email job records. */
public interface PasswordSetupEmailJobRepository
        extends Repository<PasswordSetupEmailJob, UUID>
{
    /**
     * Saves the password setup email job record.
     *
     * @param job the job supplied to this operation
     * @return the resulting password setup email job
     */
    PasswordSetupEmailJob save(PasswordSetupEmailJob job);

    /**
     * Finds the password setup email job by its unique ID.
     *
     * @param id the identifier of the requested record
     * @return the matching password setup email job if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordSetupEmailJob> findById(UUID id);

    /**
     * Finds ready job for the password setup email job operation.
     *
     * @param now the time used for expiry and state checks
     * @return the matching password setup email job if present
     */
    default Optional<PasswordSetupEmailJob> findReadyJob(Instant now)
    {
        return findFirstByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
                PasswordSetupEmailJobStatus.PENDING,
                now
        );
    }

    /**
     * Finds password setup email job records matching status and next attempt at less than equal.
     *
     * @param status the status used for validation or filtering
     * @param now the time used for expiry and state checks
     * @return the matching password setup email job if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordSetupEmailJob>
    findFirstByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
            PasswordSetupEmailJobStatus status,
            Instant now
    );

    /**
     * Finds expired processing job for the password setup email job operation.
     *
     * @param now the time used for expiry and state checks
     * @return the matching password setup email job if present
     */
    default Optional<PasswordSetupEmailJob> findExpiredProcessingJob(Instant now)
    {
        return findFirstByStatusAndLeaseUntilLessThanEqualOrderByLeaseUntilAscIdAsc(
                PasswordSetupEmailJobStatus.PROCESSING,
                now
        );
    }

    /**
     * Finds password setup email job records matching status and lease until less than equal.
     *
     * @param status the status used for validation or filtering
     * @param now the time used for expiry and state checks
     * @return the matching password setup email job if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordSetupEmailJob>
    findFirstByStatusAndLeaseUntilLessThanEqualOrderByLeaseUntilAscIdAsc(
            PasswordSetupEmailJobStatus status,
            Instant now
    );
}