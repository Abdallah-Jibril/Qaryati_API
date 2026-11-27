package ps.qaryati.api.security.authentication.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.security.authentication.api.dto.ConfirmPasswordResetRequest;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PasswordResetConfirmServiceTest
{
    private static final String CORRELATION_ID = "confirm-reset-test";

    private final StaffUserRepository users = mock(StaffUserRepository.class);
    private final PasswordResetCodeRepository codes = mock(PasswordResetCodeRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final PasswordResetConfirmService service =
            new PasswordResetConfirmService(users, codes, encoder, mock(AuditLogWriter.class));
    private final UUID userId = UUID.randomUUID();
    private StaffUser user;
    private PasswordResetCode code;

    @BeforeEach
    void setUp()
    {
        user = new StaffUser(UUID.randomUUID(), "Example Editor", "editor@example.com", "old-hash", StaffRole.EDITOR);
        ReflectionTestUtils.setField(user, "id", userId);
        code = new PasswordResetCode(userId, "code-hash", Instant.now().plusSeconds(1200));
    }

    private ConfirmPasswordResetRequest request(String value, String password, String confirmation)
    {
        return new ConfirmPasswordResetRequest("editor@example.com", value, password, confirmation);
    }

    private void existingCode()
    {
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        when(codes.findByUserIdAndStatus(userId, PasswordResetCodeStatus.ACTIVE)).thenReturn(Optional.of(code));
    }

    @Test
    void successConsumesCodeUnlocksAccountAndInvalidatesOldTokens()
    {
        existingCode();
        ReflectionTestUtils.setField(user, "accountLocked", true);
        ReflectionTestUtils.setField(user, "lockedAt", Instant.now().minusSeconds(60));
        ReflectionTestUtils.setField(user, "failedLoginAttempts", 5);
        when(encoder.matches("012345", "code-hash")).thenReturn(true);
        when(encoder.encode("Password1!")).thenReturn("new-hash");

        service.confirmPasswordReset(request("012345", "Password1!", "Password1!"), CORRELATION_ID);

        assertEquals("new-hash", user.getPasswordHash());
        assertTrue(user.isPasswordSet());
        assertFalse(user.isLocked());
        assertNull(user.getLockedAt());
        assertEquals(0, user.getFailedLoginAttempts());
        assertEquals(1, user.getTokenVersion());
        assertNotNull(user.getPasswordChangedAt());
        assertEquals(PasswordResetCodeStatus.USED, code.getStatus());
        assertNotNull(code.getUsedAt());
        verify(users).save(user);
        verify(codes).save(code);
    }

    @ParameterizedTest
    @EnumSource(StaffRole.class)
    void staffOfEveryRoleCanConfirmPasswordReset(StaffRole role)
    {
        StaffUser staff = new StaffUser(UUID.randomUUID(), "Staff User", "editor@example.com", "old-hash", role);
        ReflectionTestUtils.setField(staff, "id", userId);
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(staff));
        when(codes.findByUserIdAndStatus(userId, PasswordResetCodeStatus.ACTIVE)).thenReturn(Optional.of(code));
        when(encoder.matches("012345", "code-hash")).thenReturn(true);
        when(encoder.encode("Password1!")).thenReturn("new-hash");

        service.confirmPasswordReset(request("012345", "Password1!", "Password1!"), CORRELATION_ID);

        assertTrue(staff.isPasswordSet());
        assertEquals(role, staff.getRole());
        assertEquals(PasswordResetCodeStatus.USED, code.getStatus());
    }

    @Test
    void incorrectCodeCountsAttemptsAndFifthRevokes()
    {
        existingCode();
        ConfirmPasswordResetRequest invalid = request("999999", "Password1!", "Password1!");
        for (int i = 0; i < 5; i++)
        {
            assertThrows(InvalidPasswordResetCodeException.class, () -> service.confirmPasswordReset(invalid, CORRELATION_ID));
        }
        assertEquals(5, code.getFailedVerificationAttempts());
        assertEquals(PasswordResetCodeStatus.REVOKED, code.getStatus());
        verify(users, never()).save(any());
    }

    @Test
    void rejectsExpiredCodeAndMissingAccount()
    {
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.of(user));
        PasswordResetCode expired = new PasswordResetCode(userId, "hash", Instant.now().minusSeconds(1));
        when(codes.findByUserIdAndStatus(userId, PasswordResetCodeStatus.ACTIVE)).thenReturn(Optional.of(expired));
        ConfirmPasswordResetRequest input = request("012345", "Password1!", "Password1!");
        assertThrows(InvalidPasswordResetCodeException.class, () -> service.confirmPasswordReset(input, CORRELATION_ID));
        when(users.findByEmail("editor@example.com")).thenReturn(Optional.empty());
        assertThrows(InvalidPasswordResetCodeException.class, () -> service.confirmPasswordReset(input, CORRELATION_ID));
        verifyNoInteractions(encoder);
    }

    @Test
    void rejectsMismatchedOrOverlongUtf8PasswordBeforeDatabaseAccess()
    {
        ConfirmPasswordResetRequest mismatch = request("012345", "Password1!", "Password2!");
        String longPassword = "A1!" + "é".repeat(35);
        ConfirmPasswordResetRequest overlong = request("012345", longPassword, longPassword);
        assertThrows(PasswordConfirmationMismatchException.class, () -> service.confirmPasswordReset(mismatch, CORRELATION_ID));
        assertThrows(PasswordTooLongException.class, () -> service.confirmPasswordReset(overlong, CORRELATION_ID));
        verifyNoInteractions(users, codes, encoder);
    }
}
