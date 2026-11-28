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

    private static String normalizeEmail(String email)
    {
        return requireText(email, "email", 100)
                .toLowerCase(Locale.ROOT);
    }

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

    public boolean isActive()
    {
        return accountStatus == AccountStatus.ACTIVE;
    }

    public boolean isLocked()
    {
        return accountLocked;
    }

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

    public void changeRole(StaffRole role)
    {
        this.role = Objects.requireNonNull(role, "role must not be null");
        this.tokenVersion++;
    }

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

    public void clearSecurityLock()
    {
        this.accountLocked = false;
        this.lockedAt = null;
        this.failedLoginAttempts = 0;
    }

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

    public void recordSuccessfulLogin(Instant now)
    {
        Objects.requireNonNull(now, NOW_REQUIRED);

        failedLoginAttempts = 0;
        lastLoginAt = now;
    }
}
