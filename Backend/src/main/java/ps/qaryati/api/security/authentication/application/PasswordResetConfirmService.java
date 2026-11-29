package ps.qaryati.api.security.authentication.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.api.dto.ConfirmPasswordResetRequest;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/** Validates an active one-time code and updates the staff password and session state in the same transaction. */
@Service
public class PasswordResetConfirmService
{
    private static final int MAX_PASSWORD_BYTES = 72;

    private final StaffUserRepository staffUserRepository;
    private final PasswordResetCodeRepository passwordResetCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogWriter audit;

    /**
     * Creates a password reset confirm service with its required collaborators or values.
     *
     * @param staffUserRepository the staff user repository used by this component
     * @param passwordResetCodeRepository the password reset code repository used by this component
     * @param passwordEncoder the password encoder used by this component
     * @param audit the audit log writer used by this component
     */
    public PasswordResetConfirmService(
            StaffUserRepository staffUserRepository,
            PasswordResetCodeRepository passwordResetCodeRepository,
            PasswordEncoder passwordEncoder,
            AuditLogWriter audit
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.passwordResetCodeRepository = passwordResetCodeRepository;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    /**
     * Verifies and consumes the reset code, replaces the account password, and revokes prior sessions.
     *
     * @param request the request values validated before applying the operation
     * @param correlationId the correlation identifier for tracing the request
     */
    @Transactional(noRollbackFor = InvalidPasswordResetCodeException.class)
    public void confirmPasswordReset(ConfirmPasswordResetRequest request, String correlationId)
    {
        if (!request.newPassword().equals(request.confirmPassword()))
        {
            throw new PasswordConfirmationMismatchException();
        }

        int passwordBytes = request.newPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (passwordBytes > MAX_PASSWORD_BYTES)
        {
            throw new PasswordTooLongException();
        }

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        StaffUser staffUser = staffUserRepository.findByEmail(email)
                .orElseThrow(InvalidPasswordResetCodeException::new);

        PasswordResetCode resetCode = passwordResetCodeRepository
                .findByUserIdAndStatus(
                        staffUser.getId(),
                        PasswordResetCodeStatus.ACTIVE
                )
                .orElseThrow(InvalidPasswordResetCodeException::new);

        Instant now = Instant.now();

        if (!resetCode.isUsableAt(now))
        {
            throw new InvalidPasswordResetCodeException();
        }

        if (!passwordEncoder.matches(request.code(), resetCode.getCodeHash()))
        {
            resetCode.recordFailedVerification(now);
            passwordResetCodeRepository.save(resetCode);

            throw new InvalidPasswordResetCodeException();
        }

        String encodedPassword = passwordEncoder.encode(request.newPassword());

        var before = securityState(staffUser);
        staffUser.setNewPassword(encodedPassword, now);
        resetCode.markAsUsed(now);

        staffUserRepository.save(staffUser);
        passwordResetCodeRepository.save(resetCode);
        audit.write(AuditContext.staff(staffUser.getId(), staffUser.getRole(), correlationId),
                new AuditEvent("PASSWORD_RESET_COMPLETED", "STAFF_USER", staffUser.getId(), "PASSWORD_SET"),
                before, securityState(staffUser));
    }

    /**
     * Captures staff security fields used in the password reset audit entry.
     *
     * @param staffUser the staff user supplied to this operation
     * @return the resulting map
     */
    private Map<String, Object> securityState(StaffUser staffUser)
    {
        return Map.of("passwordSet", staffUser.isPasswordSet(), "locked", staffUser.isLocked(),
                "failedLoginAttempts", staffUser.getFailedLoginAttempts());
    }
}
