package ps.qaryati.api.security.authentication.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.alert.application.SystemAlertService;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

/** Applies the workflow rules for authentication. */
@Service
public class AuthenticationService
{
    private final StaffUserRepository staffUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final SystemAlertService alerts;
    private final AuditLogWriter audit;

    /**
     * Creates an authentication service with its required collaborators or values.
     *
     * @param staffUserRepository the staff user repository used by this component
     * @param passwordEncoder the password encoder used by this component
     * @param jwtTokenService the JWT token service used by this component
     * @param alerts the system alert service used by this component
     * @param audit the audit log writer used by this component
     */
    public AuthenticationService(
            StaffUserRepository staffUserRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            SystemAlertService alerts,
            AuditLogWriter audit
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.alerts = alerts;
        this.audit = audit;
    }

    /**
     * Verifies credentials, updates login state, and issues an access token for an eligible staff member.
     *
     * @param loginRequest the login request supplied to this operation
     * @param correlationId the correlation identifier for tracing the request
     * @return the resulting login response
     */
    @Transactional(noRollbackFor = {
            InvalidCredentialsException.class,
            AccountLockedException.class,
            AccountNotActiveException.class
    })
    public LoginResponse login(LoginRequest loginRequest, String correlationId)
    {
        String email = loginRequest.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        StaffUser staffUser = staffUserRepository.findByEmail(email)
                .orElseThrow(() ->
                {
                    recordRejectedLogin(null, AuditEvent.Outcome.FAILURE, "INVALID_CREDENTIALS", correlationId);
                    return new InvalidCredentialsException();
                });

        if (staffUser.isLocked())
        {
            recordRejectedLogin(staffUser.getId(), AuditEvent.Outcome.DENIED, "ACCOUNT_LOCKED", correlationId);
            throw new AccountLockedException();
        }

        if (!staffUser.isActive())
        {
            recordRejectedLogin(staffUser.getId(), AuditEvent.Outcome.DENIED, "ACCOUNT_NOT_ACTIVE", correlationId);
            throw new AccountNotActiveException();
        }

        if (!staffUser.isPasswordSet())
        {
            recordRejectedLogin(staffUser.getId(), AuditEvent.Outcome.DENIED, "PASSWORD_NOT_SET", correlationId);
            throw new InvalidCredentialsException();
        }

        if (!passwordEncoder.matches(loginRequest.password(), staffUser.getPasswordHash()))
        {
            staffUser.recordFailedLogin(Instant.now());
            staffUserRepository.save(staffUser);
            recordRejectedLogin(staffUser.getId(), AuditEvent.Outcome.FAILURE, "INVALID_CREDENTIALS", correlationId);

            if (staffUser.isLocked())
            {
                alerts.recordAccountLock(staffUser, correlationId);
                throw new AccountLockedException();
            }

            throw new InvalidCredentialsException();
        }

        staffUser.recordSuccessfulLogin(Instant.now());
        staffUserRepository.save(staffUser);

        String accessToken = jwtTokenService.generateAccessToken(staffUser);
        audit.write(AuditContext.staff(staffUser.getId(), staffUser.getRole(), correlationId),
                new AuditEvent("STAFF_LOGIN_SUCCEEDED", "STAFF_USER", staffUser.getId(), "LOGIN_SUCCEEDED"),
                null, null);

        return new LoginResponse(
                accessToken,
                staffUser.getRole(),
                28_800
        );
    }

    /**
     * Records the rejected attempt and the account state relevant to the audit entry.
     *
     * @param subjectUserId the subject user ID ID
     * @param outcome the outcome supplied to this operation
     * @param reason the reason recorded for the action
     * @param correlationId the correlation identifier for tracing the request
     */
    private void recordRejectedLogin(UUID subjectUserId, AuditEvent.Outcome outcome, String reason, String correlationId)
    {
        audit.write(AuditContext.system(subjectUserId, correlationId),
                new AuditEvent("STAFF_LOGIN_FAILED", "STAFF_USER", subjectUserId, reason, outcome),
                null, null);
    }
}
