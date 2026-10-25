package ps.qaryati.api.security.authentication.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaffUserTest
{
    @Test
    void shouldNormalizeValuesAndCreateActiveAccount()
    {
        StaffUser staffUser = new StaffUser(
                UUID.randomUUID(),
                " Abdallah Jibril ",
                " ABDALLAH@QARYATI.PS ",
                " hashed-password ",
                StaffRole.ADMIN
        );

        assertAll(
                () -> assertEquals("Abdallah Jibril", staffUser.getFullName()),
                () -> assertEquals("abdallah@qaryati.ps", staffUser.getEmail()),
                () -> assertEquals("hashed-password", staffUser.getPasswordHash()),
                () -> assertEquals(StaffRole.ADMIN, staffUser.getRole()),
                () -> assertEquals(AccountStatus.ACTIVE, staffUser.getAccountStatus()),
                () -> assertFalse(staffUser.isLocked()),
                () -> assertEquals(0, staffUser.getFailedLoginAttempts())
        );
    }

    @Test
    void shouldLockAccountOnFifthFailedLogin()
    {
        StaffUser staffUser = staffUser();
        Instant lockedAt = Instant.parse("2026-10-25T10:00:00Z");

        for (int attempt = 0; attempt < 4; attempt++)
        {
            staffUser.recordFailedLogin(lockedAt.minusSeconds(4 - attempt));
        }

        staffUser.recordFailedLogin(lockedAt);

        assertAll(
                () -> assertEquals(5, staffUser.getFailedLoginAttempts()),
                () -> assertTrue(staffUser.isLocked()),
                () -> assertEquals(lockedAt, staffUser.getLockedAt())
        );
    }

    @Test
    void shouldResetFailedAttemptsAndStoreSuccessfulLoginTime()
    {
        StaffUser staffUser = staffUser();
        Instant successfulLoginAt = Instant.parse("2026-10-25T10:00:00Z");

        staffUser.recordFailedLogin(successfulLoginAt.minusSeconds(2));
        staffUser.recordFailedLogin(successfulLoginAt.minusSeconds(1));
        staffUser.recordSuccessfulLogin(successfulLoginAt);

        assertAll(
                () -> assertEquals(0, staffUser.getFailedLoginAttempts()),
                () -> assertEquals(successfulLoginAt, staffUser.getLastLoginAt())
        );
    }

    @Test
    void shouldRejectBlankFullName()
    {
        assertThrows(
                IllegalArgumentException.class,
                () -> new StaffUser(
                        UUID.randomUUID(),
                        " ",
                        "admin@qaryati.ps",
                        "hashed-password",
                        StaffRole.ADMIN
                )
        );
    }

    private StaffUser staffUser()
    {
        return new StaffUser(
                UUID.randomUUID(),
                "Abdallah Jibril",
                "admin@qaryati.ps",
                "hashed-password",
                StaffRole.ADMIN
        );
    }
}
