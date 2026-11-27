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

@Service
public class StaffUserCommandService
{
    private final SecureRandom secureRandom = new SecureRandom();

    private final StaffUserSearchRepository staffUserSearchRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordSetupService passwordSetupService;
    private final AuditLogWriter audit;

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

    private String generateRandomPassword()
    {
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);
    }
}
