package ps.qaryati.api.security.authentication.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Persistent mail delivery job with an attempt counter and processing lease. */
@Getter
@Entity
@Table(name = "password_setup_email_jobs")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PasswordSetupEmailJob extends BaseEntity
{
    private static final int MAX_ATTEMPTS = 4;

    @Column(name = "password_reset_code_id", nullable = false, unique = true)
    private UUID passwordResetCodeId;

    @Column(name = "encrypted_code")
    private byte[] encryptedCode;

    @Column(name = "encryption_nonce")
    private byte[] encryptionNonce;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PasswordSetupEmailJobStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "first_attempt_at")
    private Instant firstAttemptAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @Column(name = "sent_at")
    private Instant sentAt;

    /**
     * Creates a password setup email job from the supplied values.
     *
     * @param passwordResetCodeId the password reset code ID ID
     * @param encryptedCode the encrypted code supplied to this operation
     * @param encryptionNonce the encryption nonce supplied to this operation
     * @param nextAttemptAt the next attempt at supplied to this operation
     */
    public PasswordSetupEmailJob(
            UUID passwordResetCodeId,
            byte[] encryptedCode,
            byte[] encryptionNonce,
            Instant nextAttemptAt
    )
    {
        this.passwordResetCodeId = Objects.requireNonNull(
                passwordResetCodeId,
                "passwordResetCodeId must not be null"
        );

        this.encryptedCode = Objects.requireNonNull(
                encryptedCode,
                "encryptedCode must not be null"
        ).clone();

        this.encryptionNonce = Objects.requireNonNull(
                encryptionNonce,
                "encryptionNonce must not be null"
        ).clone();

        this.nextAttemptAt = Objects.requireNonNull(
                nextAttemptAt,
                "nextAttemptAt must not be null"
        );

        this.status = PasswordSetupEmailJobStatus.PENDING;
        this.attemptCount = 0;
    }

    /**
     * Claims the delivery job for an attempt with a bounded processing lease.
     *
     * @param now the time used for expiry and state checks
     * @param leaseUntil the lease until supplied to this operation
     */
    public void claim(Instant now, Instant leaseUntil)
    {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(leaseUntil, "leaseUntil must not be null");

        if (status != PasswordSetupEmailJobStatus.PENDING)
        {
            throw new IllegalStateException("Email job is not pending");
        }

        if (now.isBefore(nextAttemptAt))
        {
            throw new IllegalStateException("Email job is not ready yet");
        }

        if (attemptCount >= MAX_ATTEMPTS)
        {
            throw new IllegalStateException("Maximum email attempts reached");
        }

        if (!leaseUntil.isAfter(now))
        {
            throw new IllegalArgumentException("Lease must end after now");
        }

        if (firstAttemptAt == null)
        {
            firstAttemptAt = now;
        }

        attemptCount++;
        status = PasswordSetupEmailJobStatus.PROCESSING;
        this.leaseUntil = leaseUntil;
    }

    /**
     * Marks the password setup email job as sent.
     *
     * @param expectedAttempt the expected attempt supplied to this operation
     * @param now the time used for expiry and state checks
     */
    public void markSent(int expectedAttempt, Instant now)
    {
        Objects.requireNonNull(now, "now must not be null");
        requireCurrentAttempt(expectedAttempt);

        status = PasswordSetupEmailJobStatus.SENT;
        sentAt = now;
        leaseUntil = null;

        clearEncryptedCode();
    }

    /**
     * Schedules backoff before the next eligible delivery attempt.
     *
     * @param expectedAttempt the expected attempt supplied to this operation
     * @param nextAttemptAt the next attempt at supplied to this operation
     */
    public void reschedule(int expectedAttempt, Instant nextAttemptAt)
    {
        Objects.requireNonNull(nextAttemptAt, "nextAttemptAt must not be null");
        requireCurrentAttempt(expectedAttempt);

        if (attemptCount >= MAX_ATTEMPTS)
        {
            throw new IllegalStateException("Maximum email attempts reached");
        }

        status = PasswordSetupEmailJobStatus.PENDING;
        this.nextAttemptAt = nextAttemptAt;
        leaseUntil = null;
    }

    /**
     * Marks the password setup email job as failed.
     *
     * @param expectedAttempt the expected attempt supplied to this operation
     */
    public void markFailed(int expectedAttempt)
    {
        requireCurrentAttempt(expectedAttempt);

        status = PasswordSetupEmailJobStatus.FAILED;
        leaseUntil = null;

        clearEncryptedCode();
    }

    /**
     * Requires current attempt before continuing the password setup email job operation.
     *
     * @param expectedAttempt the expected attempt supplied to this operation
     */
    private void requireCurrentAttempt(int expectedAttempt)
    {
        if (status != PasswordSetupEmailJobStatus.PROCESSING
                || attemptCount != expectedAttempt)
        {
            throw new IllegalStateException("Email attempt is no longer current");
        }
    }

    /** Clears the encrypted code from the password setup email job. */
    private void clearEncryptedCode()
    {
        encryptedCode = null;
        encryptionNonce = null;
    }
}