package ps.qaryati.api.security.authentication.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.administration.alert.application.SystemAlertService;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.security.authentication.api.dto.LoginRequest;
import ps.qaryati.api.security.authentication.api.dto.LoginResponse;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest
{
    private static final String CORRELATION_ID = "staff-login-test";

    @Mock
    private StaffUserRepository staffUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private SystemAlertService alerts;
    @Mock
    private AuditLogWriter audit;

    private AuthenticationService authenticationService;

    @BeforeEach
    void setUp()
    {
        authenticationService = new AuthenticationService(
                staffUserRepository,
                passwordEncoder,
                jwtTokenService,
                alerts,
                audit
        );
    }

    @Test
    void shouldRejectLoginBeforePasswordIsSet()
    {
        StaffUser staffUser = staffUser();
        ReflectionTestUtils.setField(staffUser, "passwordSet", false);
        LoginRequest request = loginRequest();
        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.of(staffUser));

        assertThrows(InvalidCredentialsException.class, () -> authenticationService.login(request, CORRELATION_ID));
        verifyNoInteractions(passwordEncoder, jwtTokenService);
    }

    @Test
    void shouldReturnAccessTokenWhenCredentialsAreValid()
    {
        StaffUser staffUser = staffUser();

        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.of(staffUser));

        when(passwordEncoder.matches("ExamplePassword123!", "hashed-password"))
                .thenReturn(true);

        when(jwtTokenService.generateAccessToken(staffUser))
                .thenReturn("access-token");

        LoginResponse result = authenticationService.login(loginRequest(), CORRELATION_ID);

        assertAll(
                () -> assertEquals("access-token", result.accessToken()),
                () -> assertEquals(StaffRole.ADMIN, result.role()),
                () -> assertEquals(28_800, result.expiresIn()),
                () -> assertEquals(0, staffUser.getFailedLoginAttempts()),
                () -> assertNotNull(staffUser.getLastLoginAt())
        );

        verify(staffUserRepository).save(staffUser);
        verify(jwtTokenService).generateAccessToken(staffUser);
    }

    @Test
    void shouldRejectUnknownEmailWithoutGeneratingToken()
    {
        LoginRequest loginRequest = loginRequest();

        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.empty());

        assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService.login(loginRequest, CORRELATION_ID)
        );

        verifyNoInteractions(passwordEncoder, jwtTokenService);
    }

    @Test
    void shouldRecordFailedLoginWhenPasswordIsIncorrect()
    {
        StaffUser staffUser = staffUser();
        LoginRequest loginRequest = loginRequest();

        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.of(staffUser));

        when(passwordEncoder.matches("ExamplePassword123!", "hashed-password"))
                .thenReturn(false);

        assertThrows(
                InvalidCredentialsException.class,
                () -> authenticationService.login(loginRequest, CORRELATION_ID)
        );

        assertEquals(1, staffUser.getFailedLoginAttempts());

        verify(staffUserRepository).save(staffUser);
        verifyNoInteractions(jwtTokenService, alerts);
    }

    @Test
    void shouldLockAccountOnFifthFailedLogin()
    {
        StaffUser staffUser = staffUser();
        LoginRequest loginRequest = loginRequest();

        for (int attempt = 0; attempt < 4; attempt++)
        {
            staffUser.recordFailedLogin(Instant.now());
        }

        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.of(staffUser));

        when(passwordEncoder.matches("ExamplePassword123!", "hashed-password"))
                .thenReturn(false);

        assertThrows(
                AccountLockedException.class,
                () -> authenticationService.login(loginRequest, CORRELATION_ID)
        );

        assertAll(
                () -> assertEquals(5, staffUser.getFailedLoginAttempts()),
                () -> assertTrue(staffUser.isLocked()),
                () -> assertNotNull(staffUser.getLockedAt())
        );

        verify(staffUserRepository).save(staffUser);
        verify(alerts).recordAccountLock(staffUser, CORRELATION_ID);
        verifyNoInteractions(jwtTokenService);
    }

    @Test
    void shouldRejectLockedAccountBeforeCheckingPassword()
    {
        StaffUser staffUser = staffUser();
        LoginRequest loginRequest = loginRequest();

        for (int attempt = 0; attempt < 5; attempt++)
        {
            staffUser.recordFailedLogin(Instant.now());
        }

        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.of(staffUser));

        assertThrows(
                AccountLockedException.class,
                () -> authenticationService.login(loginRequest, CORRELATION_ID)
        );

        verifyNoInteractions(passwordEncoder, jwtTokenService, alerts);
    }

    @Test
    void shouldRejectAccountThatIsNotActive()
    {
        StaffUser staffUser = staffUser();
        LoginRequest loginRequest = loginRequest();
        ReflectionTestUtils.setField(
                staffUser,
                "accountStatus",
                AccountStatus.SUSPENDED
        );

        when(staffUserRepository.findByEmail("admin@qaryati.ps"))
                .thenReturn(Optional.of(staffUser));

        assertThrows(
                AccountNotActiveException.class,
                () -> authenticationService.login(loginRequest, CORRELATION_ID)
        );

        verifyNoInteractions(passwordEncoder, jwtTokenService);
    }

    private StaffUser staffUser()
    {
        StaffUser user = new StaffUser(
                UUID.randomUUID(),
                "Abdallah Jibril",
                "admin@qaryati.ps",
                "hashed-password",
                StaffRole.ADMIN
        );
        ReflectionTestUtils.setField(user, "passwordSet", true);
        return user;
    }

    private LoginRequest loginRequest()
    {
        return new LoginRequest(
                "admin@qaryati.ps",
                "ExamplePassword123!"
        );
    }
}
