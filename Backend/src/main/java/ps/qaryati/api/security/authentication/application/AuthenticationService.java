package ps.qaryati.api.security.authentication.application;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.alert.application.SystemAlertService;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Locale;

@Service
public class AuthenticationService
{
    private final StaffUserRepository staffUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final SystemAlertService alerts;

    public AuthenticationService(
            StaffUserRepository staffUserRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            SystemAlertService alerts
    )
    {
        this.staffUserRepository = staffUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.alerts = alerts;
    }

    @Transactional(noRollbackFor = {
            InvalidCredentialsException.class,
            AccountLockedException.class
    })
    public LoginResponse login(LoginRequest loginRequest, String correlationId)
    {
        String email = loginRequest.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        StaffUser staffUser = staffUserRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        if (staffUser.isLocked())
        {
            throw new AccountLockedException();
        }

        if (!staffUser.isActive())
        {
            throw new AccountNotActiveException();
        }

        if (!staffUser.isPasswordSet())
        {
            throw new InvalidCredentialsException();
        }

        if (!passwordEncoder.matches(loginRequest.password(), staffUser.getPasswordHash()))
        {
            staffUser.recordFailedLogin(Instant.now());
            staffUserRepository.save(staffUser);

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

        return new LoginResponse(
                accessToken,
                staffUser.getRole(),
                28_800
        );
    }
}
