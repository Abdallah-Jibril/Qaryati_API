package ps.qaryati.api.security.authentication.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJob;
import ps.qaryati.api.security.authentication.domain.PasswordSetupEmailJobStatus;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.PasswordSetupEmailJobRepository;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Service
public class PasswordSetupEmailJobClaimService
{
    private static final int LEASE_MINUTES = 2;

    private final PasswordSetupEmailJobRepository emailJobRepository;
    private final PasswordResetCodeRepository resetCodeRepository;
    private final StaffUserRepository staffUserRepository;

    public PasswordSetupEmailJobClaimService(
            PasswordSetupEmailJobRepository emailJobRepository,
            PasswordResetCodeRepository resetCodeRepository,
            StaffUserRepository staffUserRepository
    )
    {
        this.emailJobRepository = emailJobRepository;
        this.resetCodeRepository = resetCodeRepository;
        this.staffUserRepository = staffUserRepository;
    }

    @Transactional
    public Optional<ClaimedEmailJob> claimNext()
    {
        Instant now = Instant.now();

        Optional<PasswordSetupEmailJob> expiredJob =
                emailJobRepository.findExpiredProcessingJob(now);

        if (expiredJob.isPresent())
        {
            PasswordSetupEmailJob job = expiredJob.get();

            handleSendFailure(
                    job,
                    job.getAttemptCount(),
                    true
            );

            return Optional.empty();
        }

        Optional<PasswordSetupEmailJob> readyJob =
                emailJobRepository.findReadyJob(now);

        if (readyJob.isEmpty())
        {
            return Optional.empty();
        }

        PasswordSetupEmailJob job = readyJob.get();

        Instant leaseUntil = now.plus(LEASE_MINUTES, ChronoUnit.MINUTES);

        job.claim(now, leaseUntil);

        Optional<PasswordResetCode> resetCodeResult =
                resetCodeRepository.findById(job.getPasswordResetCodeId());

        if (resetCodeResult.isEmpty())
        {
            job.markFailed(job.getAttemptCount());
            emailJobRepository.save(job);
            return Optional.empty();
        }

        PasswordResetCode resetCode = resetCodeResult.get();

        if (resetCode.getStatus() != PasswordResetCodeStatus.ACTIVE
                || !now.isBefore(resetCode.getExpiresAt()))
        {
            job.markFailed(job.getAttemptCount());
            emailJobRepository.save(job);
            return Optional.empty();
        }

        Optional<StaffUser> staffUserResult =
                staffUserRepository.findById(resetCode.getUserId());

        if (staffUserResult.isEmpty()
                || job.getEncryptedCode() == null
                || job.getEncryptionNonce() == null)
        {
            job.markFailed(job.getAttemptCount());
            emailJobRepository.save(job);
            return Optional.empty();
        }

        StaffUser staffUser = staffUserResult.get();

        emailJobRepository.save(job);

        return Optional.of(
                new ClaimedEmailJob(
                        job.getId(),
                        job.getAttemptCount(),
                        staffUser.getEmail(),
                        job.getEncryptedCode().clone(),
                        job.getEncryptionNonce().clone(),
                        job.getFirstAttemptAt(),
                        resetCode.getExpiresAt()
                )
        );
    }

    @Transactional
    public void markSent(UUID jobId, int attemptNumber)
    {
        Optional<PasswordSetupEmailJob> jobResult =
                emailJobRepository.findById(jobId);

        if (jobResult.isEmpty())
        {
            return;
        }

        PasswordSetupEmailJob job = jobResult.get();

        if (!isCurrentAttempt(job, attemptNumber))
        {
            return;
        }

        job.markSent(attemptNumber, Instant.now());
        emailJobRepository.save(job);
    }

    @Transactional
    public void markSendFailure(
            UUID jobId,
            int attemptNumber,
            boolean retryable
    )
    {
        Optional<PasswordSetupEmailJob> jobResult =
                emailJobRepository.findById(jobId);

        if (jobResult.isEmpty())
        {
            return;
        }

        PasswordSetupEmailJob job = jobResult.get();

        handleSendFailure(job, attemptNumber, retryable);
    }

    private void handleSendFailure(
            PasswordSetupEmailJob job,
            int attemptNumber,
            boolean retryable
    )
    {
        if (!isCurrentAttempt(job, attemptNumber))
        {
            return;
        }

        Optional<PasswordResetCode> resetCodeResult =
                resetCodeRepository.findById(job.getPasswordResetCodeId());

        if (!retryable || resetCodeResult.isEmpty())
        {
            job.markFailed(attemptNumber);
            emailJobRepository.save(job);
            return;
        }

        PasswordResetCode resetCode = resetCodeResult.get();

        if (resetCode.getStatus() != PasswordResetCodeStatus.ACTIVE)
        {
            job.markFailed(attemptNumber);
            emailJobRepository.save(job);
            return;
        }

        Optional<Instant> nextAttempt =
                PasswordSetupEmailRetrySchedule.nextAttemptAt(
                        job.getFirstAttemptAt(),
                        job.getAttemptCount(),
                        resetCode.getExpiresAt(),
                        Instant.now()
                );

        if (nextAttempt.isPresent())
        {
            job.reschedule(attemptNumber, nextAttempt.get());
        }
        else
        {
            job.markFailed(attemptNumber);
        }

        emailJobRepository.save(job);
    }

    private boolean isCurrentAttempt(
            PasswordSetupEmailJob job,
            int attemptNumber
    )
    {
        return job.getStatus() == PasswordSetupEmailJobStatus.PROCESSING
                && job.getAttemptCount() == attemptNumber;
    }

    public record ClaimedEmailJob(
            UUID jobId,
            int attemptNumber,
            String recipientEmail,
            byte[] encryptedCode,
            byte[] encryptionNonce,
            Instant firstAttemptAt,
            Instant expiresAt
    )
    {
        public ClaimedEmailJob
        {
            encryptedCode = Objects.requireNonNull(encryptedCode, "encryptedCode must not be null").clone();
            encryptionNonce = Objects.requireNonNull(encryptionNonce, "encryptionNonce must not be null").clone();
        }

        @Override
        public byte[] encryptedCode()
        {
            return encryptedCode.clone();
        }

        @Override
        public byte[] encryptionNonce()
        {
            return encryptionNonce.clone();
        }

        @Override
        public boolean equals(Object other)
        {
            if (this == other)
            {
                return true;
            }

            if (!(other instanceof ClaimedEmailJob(
                    var otherJobId,
                    var otherAttemptNumber,
                    var otherRecipientEmail,
                    var otherEncryptedCode,
                    var otherEncryptionNonce,
                    var otherFirstAttemptAt,
                    var otherExpiresAt
            )))
            {
                return false;
            }

            return attemptNumber == otherAttemptNumber
                    && Objects.equals(jobId, otherJobId)
                    && Objects.equals(recipientEmail, otherRecipientEmail)
                    && Arrays.equals(encryptedCode, otherEncryptedCode)
                    && Arrays.equals(encryptionNonce, otherEncryptionNonce)
                    && Objects.equals(firstAttemptAt, otherFirstAttemptAt)
                    && Objects.equals(expiresAt, otherExpiresAt);
        }

        @Override
        public int hashCode()
        {
            int result = Objects.hash(jobId, attemptNumber, recipientEmail, firstAttemptAt, expiresAt);
            result = 31 * result + Arrays.hashCode(encryptedCode);
            return 31 * result + Arrays.hashCode(encryptionNonce);
        }

        @Override
        public String toString()
        {
            return "ClaimedEmailJob[jobId=" + jobId + ", attemptNumber=" + attemptNumber + "]";
        }
    }
}
