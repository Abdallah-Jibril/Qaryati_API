package ps.qaryati.api.administration.staffuser.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.CreateStaffUserRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserCreatedResponse;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.security.authentication.application.PasswordSetupService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Validates and applies staff user changes in the application transaction. */
@Service
public class StaffUserCommandService
{
    private final SecureRandom secureRandom = new SecureRandom();

    private final StaffUserSearchRepository staffUserSearchRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordSetupService passwordSetupService;
    private final AuditLogWriter audit;

    /**
     * Creates a staff user command service with its required collaborators or values.
     *
     * @param staffUserSearchRepository the staff user search repository used by this component
     * @param passwordEncoder the password encoder used by this component
     * @param passwordSetupService the password setup service used by this component
     * @param audit the audit log writer used by this component
     */
    public StaffUserCommandService(
            StaffUserSearchRepository staffUserSearchRepository,
            PasswordEncoder passwordEncoder,
            PasswordSetupService passwordSetupService,
            AuditLogWriter audit
    )
    {
        this.staffUserSearchRepository = staffUserSearchRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordSetupService = passwordSetupService;
        this.audit = audit;
    }

    /**
     * Creates a staff user for the staff user workflow.
     *
     * @param adminId the administrator who initiated the operation
     * @param request the request values validated before applying the operation
     * @param correlationId the correlation identifier for tracing the request
     * @return the resulting staff user created response
     */
    @Transactional
    public StaffUserCreatedResponse createStaffUser(
            UUID adminId,
            CreateStaffUserRequest request,
            String correlationId
    )
    {
        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (staffUserSearchRepository.existsByEmail(email))
        {
            throw new StaffEmailAlreadyExistsException();
        }

        String temporaryPassword = generateRandomPassword();
        String passwordHash = passwordEncoder.encode(temporaryPassword);

        StaffUser staffUser = new StaffUser(
                adminId,
                request.fullName(),
                email,
                passwordHash,
                request.role()
        );

        StaffUser savedStaffUser = staffUserSearchRepository.save(staffUser);

        UUID userId = savedStaffUser.getId();
        passwordSetupService.scheduleInitialPasswordSetup(userId);
        audit.write(new AuditContext(adminId, StaffRole.ADMIN, userId, null, null, correlationId),
                new AuditEvent("STAFF_USER_CREATED", "STAFF_USER", userId, "ACCOUNT_CREATED"),
                null, Map.of("role", savedStaffUser.getRole(), "status", savedStaffUser.getAccountStatus()));

        return StaffUserMapper.toCreatedResponse(savedStaffUser);
    }

    /**
     * Generates a random password for the staff user workflow.
     *
     * @return the generate random password value
     */
    private String generateRandomPassword()
    {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }
}
