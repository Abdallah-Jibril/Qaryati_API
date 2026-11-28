package ps.qaryati.api.security.authentication.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.PasswordResetCode;
import ps.qaryati.api.security.authentication.domain.PasswordResetCodeStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.PasswordResetCodeRepository;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordResetRequestServiceTest
{
    private static final String CORRELATION_ID = "request-reset-test";

    private final StaffUserRepository users = mock(StaffUserRepository.class);
    private final PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
    private final PasswordSetupService setup = mock(PasswordSetupService.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final PasswordResetRequestService service =
            new PasswordResetRequestService(users, codes, setup, encoder, mock(AuditLogWriter.class));
    private final UUID userId = UUID.randomUUID();
    private StaffUser user;

    @BeforeEach
    void setUp()
    {
        user = new StaffUser(UUID.randomUUID(), "Example Editor", "editor@example.com", "hash", StaffRole.EDITOR);
        ReflectionTestUtils.setField(user, "id", userId);
    }

    @Test
    void unknownEmailDoesNotScheduleEmail()
    {
        service.requestPasswordReset(" MISSING@example.com ", CORRELATION_ID);
        verify(users).findByEmail("missing@example.com");
        verifyNoInteractions(codes, setup);
        verify(encoder).encode("000000");
    }

    @Test
    void inactiveAccountDoesNotScheduleEmail()
    {
        ReflectionTestUtils.setField(user, "accountStatus", AccountStatus.SUSPENDED);
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        service.requestPasswordReset("editor@example.com", CORRELATION_ID);
        verifyNoInteractions(codes, setup);
        verify(encoder).encode("000000");
    }

    @ParameterizedTest
    @EnumSource(StaffRole.class)
    void schedulesCodeForEachStaffRoleEvenWhenLocked(StaffRole role)
    {
        ReflectionTestUtils.setField(user, "role", role);
        ReflectionTestUtils.setField(user, "accountLocked", true);
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        service.requestPasswordReset(" EDITOR@EXAMPLE.COM ", CORRELATION_ID);
        verify(setup).scheduleInitialPasswordSetup(userId);
    }

    @Test
    void rejectsAnotherCodeDuringTwoMinuteCooldownEvenIfPreviousCodeWasRevoked()
    {
        PasswordResetCode code = codeCreatedSecondsAgo(30);
        Instant now = Instant.now();
        code.revoke(now);
        assertThrows(IllegalStateException.class, () -> code.revoke(now));
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        when(codes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(code));
        service.requestPasswordReset("editor@example.com", CORRELATION_ID);
        verify(codes, never()).findByUserIdAndStatus(any(), any());
        verifyNoInteractions(setup);
        verify(encoder).encode("000000");
    }

    @Test
    void replacesAndFlushesPriorActiveCodeBeforeCreatingNewOne()
    {
        PasswordResetCode code = codeCreatedSecondsAgo(121);
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        when(codes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(code));
        when(codes.findByUserIdAndStatus(userId, PasswordResetCodeStatus.ACTIVE)).thenReturn(Optional.of(code));
        service.requestPasswordReset("editor@example.com", CORRELATION_ID);
        assertEquals(PasswordResetCodeStatus.REVOKED, code.getStatus());
        assertNotNull(code.getRevokedAt());
        var order = inOrder(codes, setup);
        order.verify(codes).save(code);
        order.verify(codes).flush();
        order.verify(setup).scheduleInitialPasswordSetup(userId);
    }

    @Test
    void schedulesAfterCooldownWhenNoActiveCodeRemains()
    {
        PasswordResetCode code = codeCreatedSecondsAgo(121);
        code.revoke(Instant.now());
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        when(codes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(code));
        service.requestPasswordReset("editor@example.com", CORRELATION_ID);
        verify(setup).scheduleInitialPasswordSetup(userId);
        verify(codes, never()).flush();
    }

    private PasswordResetCode codeCreatedSecondsAgo(long seconds)
    {
        PasswordResetCode code = new PasswordResetCode(userId, "hash", Instant.now().plusSeconds(1200));
        ReflectionTestUtils.setField(code, "createdAt", Instant.now().minusSeconds(seconds));
        return code;
    }
}
