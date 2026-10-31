package ps.qaryati.api.administration.staffuser.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.CreateStaffUserRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserCreatedResponse;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.security.authentication.application.PasswordSetupService;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

@Service
public class StaffUserCommandService
{
    private final SecureRandom secureRandom = new SecureRandom();

    private final StaffUserSearchRepository staffUserSearchRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordSetupService passwordSetupService;

    public StaffUserCommandService(
            StaffUserSearchRepository staffUserSearchRepository,
            PasswordEncoder passwordEncoder,
            PasswordSetupService passwordSetupService
    )
    {
        this.staffUserSearchRepository = staffUserSearchRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordSetupService = passwordSetupService;
    }

    @Transactional
    public StaffUserCreatedResponse createStaffUser(
            UUID adminId,
            CreateStaffUserRequest request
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

        passwordSetupService.scheduleInitialPasswordSetup(
                savedStaffUser.getId()
        );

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