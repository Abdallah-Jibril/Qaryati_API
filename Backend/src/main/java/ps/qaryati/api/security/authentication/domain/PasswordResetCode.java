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

/** Hashed verification code with expiry, failed-verification count, and lifecycle state. */
@Getter
@Entity
@Table(name = "password_reset_codes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PasswordResetCode extends BaseEntity
{
    private static final String NOW_REQUIRED = "now must not be null";

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "code_hash", nullable = false, length = 255)
    private String codeHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PasswordResetCodeStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "failed_verification_attempts", nullable = false)
    private int failedVerificationAttempts;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    /**
     * Creates a password reset code from the supplied values.
     *
     * @param userId the target staff account ID
     * @param codeHash the code hash supplied to this operation
     * @param expiresAt the expires at supplied to this operation
     */
    public PasswordResetCode(
            UUID userId,
            String codeHash,
            Instant expiresAt
    )
    {
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.codeHash = Objects.requireNonNull(codeHash, "codeHash must not be null");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");

        this.status = PasswordResetCodeStatus.ACTIVE;
        this.failedVerificationAttempts = 0;
    }

    /**
     * Checks whether usable at applies to the password reset code.
     *
     * @param now the time used for expiry and state checks
     * @return whether the stated condition holds
     */
    public boolean isUsableAt(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        return status == PasswordResetCodeStatus.ACTIVE
                && now.isBefore(expiresAt);
    }

    /**
     * Marks the password reset code as as used.
     *
     * @param now the time used for expiry and state checks
     */
    public void markAsUsed(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        if (!isUsableAt(now))
        {
            throw new IllegalStateException("Password reset code is not usable");
        }

        status = PasswordResetCodeStatus.USED;
        usedAt = now;
    }

    /**
     * Records failed verification for the password reset code.
     *
     * @param now the time used for expiry and state checks
     */
    public void recordFailedVerification(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        if (status != PasswordResetCodeStatus.ACTIVE)
        {
            throw new IllegalStateException("Password reset code is not active");
        }

        failedVerificationAttempts++;

        if (failedVerificationAttempts >= 5)
        {
            status = PasswordResetCodeStatus.REVOKED;
            revokedAt = now;
        }
    }

    /**
     * Makes a pending code unusable and records when it was revoked.
     *
     * @param now the time used for expiry and state checks
     */
    public void revoke(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        if (status != PasswordResetCodeStatus.ACTIVE)
        {
            throw new IllegalStateException("Password reset code is not active");
        }

        status = PasswordResetCodeStatus.REVOKED;
        revokedAt = now;
    }
}
