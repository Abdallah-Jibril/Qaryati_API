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
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/** Staff account identity, role, login state, and token version. */
@Getter
@Entity
@Table(name = "staff_users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StaffUser extends BaseEntity
{
    private static final String NOW_REQUIRED = "now must not be null";

    @Column(name = "created_by_admin_id", nullable = false, updatable = false)
    private UUID createdByAdminId;

    @Column(name = "full_name", nullable = false, length = 70)
    private String fullName;

    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "password_set", nullable = false)
    private boolean passwordSet;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private StaffRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 20)
    private AccountStatus accountStatus;

    @Column(name = "account_locked", nullable = false)
    private boolean accountLocked;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @Column(name = "rejected_submission_count", nullable = false)
    private int rejectedSubmissionCount;

    @Column(name = "token_version", nullable = false)
    private long tokenVersion;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "password_changed_at")
    private Instant passwordChangedAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /**
     * Creates a staff user with its required collaborators or values.
     *
     * @param createdByAdminId the created by admin ID ID
     * @param fullName the full name supplied to this operation
     * @param email the email supplied to this operation
     * @param passwordHash the password hash supplied to this operation
     * @param role the role supplied to this operation
     */
    public StaffUser(
            UUID createdByAdminId,
            String fullName,
            String email,
            String passwordHash,
            StaffRole role
    )
    {
        this.createdByAdminId = Objects.requireNonNull(
                createdByAdminId,
                "createdByAdminId must not be null"
        );

        this.fullName = requireText(fullName, "fullName", 70);
        this.email = normalizeEmail(email);
        this.passwordHash = requireText(passwordHash, "passwordHash", 255);
        this.role = Objects.requireNonNull(role, "role must not be null");

        this.passwordSet = false;
        this.accountStatus = AccountStatus.ACTIVE;
        this.accountLocked = false;
        this.failedLoginAttempts = 0;
        this.rejectedSubmissionCount = 0;
        this.tokenVersion = 0;
    }

    /**
     * Normalizes email for the staff user operation.
     *
     * @param email the email supplied to this operation
     * @return the normalize email value
     */
    private static String normalizeEmail(String email)
    {
        return requireText(email, "email", 100)
                .toLowerCase(Locale.ROOT);
    }

    /**
     * Requires text before continuing the staff user operation.
     *
     * @param value the value to convert or validate
     * @param fieldName the field name supplied to this operation
     * @param maximumLength the maximum length supplied to this operation
     * @return the require text value
     */
    private static String requireText(
            String value,
            String fieldName,
            int maximumLength
    )
    {
        if (value == null || value.isBlank())
        {
            throw new IllegalArgumentException(
                    fieldName + " must not be blank"
            );
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength)
        {
            throw new IllegalArgumentException(
                    fieldName + " must not exceed "
                            + maximumLength
                            + " characters"
            );
        }

        return normalizedValue;
    }

    /**
     * Checks whether active applies to the staff user.
     *
     * @return whether the stated condition holds
     */
    public boolean isActive()
    {
        return accountStatus == AccountStatus.ACTIVE;
    }

    /**
     * Checks whether locked applies to the staff user.
     *
     * @return whether the stated condition holds
     */
    public boolean isLocked()
    {
        return accountLocked;
    }

    /**
     * Updates the profile with the supplied values.
     *
     * @param fullName the full name supplied to this operation
     * @param email the email supplied to this operation
     */
    public void updateProfile(String fullName, String email)
    {
        if (fullName != null)
        {
            this.fullName = requireText(fullName, "fullName", 70);
        }
        if (email != null)
        {
            this.email = normalizeEmail(email);
        }
    }

    /**
     * Sets the new administrative account state.
     *
     * @param status the status used for validation or filtering
     * @return whether the stated condition holds
     */
    public boolean changeAccountStatus(AccountStatus status)
    {
        Objects.requireNonNull(status, "status must not be null");
        if (accountStatus == status)
        {
            return false;
        }

        accountStatus = status;
        tokenVersion++;
        return true;
    }

    /**
     * Sets the account’s new staff role.
     *
     * @param role the role supplied to this operation
     */
    public void changeRole(StaffRole role)
    {
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.tokenVersion++;
    }

    /**
     * Stores the encoded password, resets lockout state, and advances the token version.
     *
     * @param encodedPassword the hashed password to store
     * @param now the time used for expiry and state checks
     */
    public void setNewPassword(String encodedPassword, Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        this.passwordHash = requireText(
                encodedPassword,
                "encodedPassword",
                255
        );
        this.passwordSet = true;
        this.passwordChangedAt = now;
        this.tokenVersion++;
        clearSecurityLock();
    }

    /** Clears the login lock and resets the failed-attempt count. */
    public void clearSecurityLock()
    {
        this.accountLocked = false;
        this.lockedAt = null;
        this.failedLoginAttempts = 0;
    }

    /**
     * Records failed login for the staff user.
     *
     * @param now the time used for expiry and state checks
     */
    public void recordFailedLogin(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        if (accountLocked)
        {
            return;
        }

        failedLoginAttempts++;

        if (failedLoginAttempts >= 5)
        {
            accountLocked = true;
            lockedAt = now;
        }
    }

    /**
     * Records successful login for the staff user.
     *
     * @param now the time used for expiry and state checks
     */
    public void recordSuccessfulLogin(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        failedLoginAttempts = 0;
        lastLoginAt = now;
    }

    /** Counts one rejected submission for the editor rejection alert rule. */
    public void recordRejectedSubmission()
    {
        rejectedSubmissionCount++;
    }
}
