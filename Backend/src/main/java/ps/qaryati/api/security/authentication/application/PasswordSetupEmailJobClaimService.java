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

/** Claims and advances queued email jobs within independent transactions. */
@Service
public class PasswordSetupEmailJobClaimService
{
    private static final int LEASE_MINUTES = 2;

    private final PasswordSetupEmailJobRepository emailJobRepository;
    private final PasswordResetCodeRepository resetCodeRepository;
    private final StaffUserRepository staffUserRepository;

    /**
     * Creates a password setup email job claim service from the supplied values.
     *
     * @param emailJobRepository the password setup email job repository used by this component
     * @param resetCodeRepository the password reset code repository used by this component
     * @param staffUserRepository the staff user repository used by this component
     */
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

    /**
     * Claims the next eligible mail job and returns its payload and current attempt.
     *
     * @return the matching claimed email job if present
     */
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

    /**
     * Marks the password setup email job claim as sent.
     *
     * @param jobId the job ID ID
     * @param attemptNumber the attempt number supplied to this operation
     */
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

    /**
     * Marks the password setup email job claim as send failure.
     *
     * @param jobId the job ID ID
     * @param attemptNumber the attempt number supplied to this operation
     * @param retryable the retryable supplied to this operation
     */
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

    /**
     * Reschedules an eligible retry or marks the current attempt as failed.
     *
     * @param job the job supplied to this operation
     * @param attemptNumber the attempt number supplied to this operation
     * @param retryable the retryable supplied to this operation
     */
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

    /**
     * Checks whether current attempt applies to the password setup email job claim.
     *
     * @param job the job supplied to this operation
     * @param attemptNumber the attempt number supplied to this operation
     * @return whether the stated condition holds
     */
    private boolean isCurrentAttempt(
            PasswordSetupEmailJob job,
            int attemptNumber
    )
    {
        return job.getStatus() == PasswordSetupEmailJobStatus.PROCESSING
                && job.getAttemptCount() == attemptNumber;
    }

    /**
     * Delivery payload tied to the attempt that claimed the mail job.
     *
     * @param jobId the job ID ID
     * @param attemptNumber the attempt number supplied to this operation
     * @param recipientEmail the recipient email supplied to this operation
     * @param encryptedCode the encrypted code supplied to this operation
     * @param encryptionNonce the encryption nonce supplied to this operation
     * @param firstAttemptAt the first attempt at supplied to this operation
     * @param expiresAt the expires at supplied to this operation
     */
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
        /**
         * Creates a claimed email job from the supplied values.
         *
         * @param jobId the job ID ID
         * @param attemptNumber the attempt number supplied to this operation
         * @param recipientEmail the recipient email supplied to this operation
         * @param encryptedCode the encrypted code supplied to this operation
         * @param encryptionNonce the encryption nonce supplied to this operation
         * @param firstAttemptAt the first attempt at supplied to this operation
         * @param expiresAt the expires at supplied to this operation
         */
        public ClaimedEmailJob
        {
            encryptedCode = Objects.requireNonNull(encryptedCode, "encryptedCode must not be null").clone();
            encryptionNonce = Objects.requireNonNull(encryptionNonce, "encryptionNonce must not be null").clone();
        }

        /**
         * Returns the encrypted code for this claimed email job.
         *
         * @return the resulting byte[]
         */
        @Override
        public byte[] encryptedCode()
        {
            return encryptedCode.clone();
        }

        /**
         * Returns the encryption nonce for this claimed email job.
         *
         * @return the resulting byte[]
         */
        @Override
        public byte[] encryptionNonce()
        {
            return encryptionNonce.clone();
        }

        /**
         * Compares the claimed email job value with another object.
         *
         * @param other the other supplied to this operation
         * @return whether the stated condition holds
         */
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

        /**
         * Returns the hash code of the claimed email job value.
         *
         * @return the computed numeric value
         */
        @Override
        public int hashCode()
        {
            int result = Objects.hash(jobId, attemptNumber, recipientEmail, firstAttemptAt, expiresAt);
            result = 31 * result + Arrays.hashCode(encryptedCode);
            return 31 * result + Arrays.hashCode(encryptionNonce);
        }

        /**
         * Returns a diagnostic representation of the claimed email job value.
         *
         * @return the to string value
         */
        @Override
        public String toString()
        {
            return "ClaimedEmailJob[jobId=" + jobId + ", attemptNumber=" + attemptNumber + "]";
        }
    }
}
