package ps.qaryati.api.security.authentication.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJob;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJobStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PasswordSetupEmailJobRepository
        extends Repository<PasswordSetupEmailJob, UUID>
{
    PasswordSetupEmailJob save(PasswordSetupEmailJob job);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordSetupEmailJob> findById(UUID id);

    default Optional<PasswordSetupEmailJob> findReadyJob(Instant now)
    {
        return findFirstByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
                PasswordSetupEmailJobStatus.PENDING,
                now
        );
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordSetupEmailJob>
    findFirstByStatusAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAscIdAsc(
            PasswordSetupEmailJobStatus status,
            Instant now
    );

    default Optional<PasswordSetupEmailJob> findExpiredProcessingJob(Instant now)
    {
        return findFirstByStatusAndLeaseUntilLessThanEqualOrderByLeaseUntilAscIdAsc(
                PasswordSetupEmailJobStatus.PROCESSING,
                now
        );
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordSetupEmailJob>
    findFirstByStatusAndLeaseUntilLessThanEqualOrderByLeaseUntilAscIdAsc(
            PasswordSetupEmailJobStatus status,
            Instant now
    );
}