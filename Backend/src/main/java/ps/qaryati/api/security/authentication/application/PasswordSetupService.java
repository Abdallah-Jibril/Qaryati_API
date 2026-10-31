package ps.qaryati.api.security.authentication.application;

import java.util.UUID;

public interface PasswordSetupService
{
    void scheduleInitialPasswordSetup(UUID staffUserId);
}