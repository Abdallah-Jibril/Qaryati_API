package ps.qaryati.api.security.authentication.application;

import java.util.UUID;

/** Contract for scheduling delivery of a staff password setup code. */
public interface PasswordSetupService
{
    /**
     * Schedules verification-code delivery for a staff member setting a password.
     *
     * @param staffUserId the staff user ID ID
     */
    void scheduleInitialPasswordSetup(UUID staffUserId);
}