package ps.qaryati.api.security.authentication.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

public final class PasswordSetupEmailRetrySchedule
{
    private PasswordSetupEmailRetrySchedule()
    {
    }

    public static Optional<Instant> nextAttemptAt(
            Instant firstAttemptAt,
            int attemptCount,
            Instant expiresAt,
            Instant now
    )
    {
        Objects.requireNonNull(firstAttemptAt, "firstAttemptAt must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        Objects.requireNonNull(now, "now must not be null");

        if (attemptCount < 1 || attemptCount > 4)
        {
            throw new IllegalArgumentException(
                    "Attempt count must be between 1 and 4"
            );
        }

        if (!now.isBefore(expiresAt))
        {
            return Optional.empty();
        }

        Instant nextAttempt = switch (attemptCount)
        {
            case 1 -> firstAttemptAt.plus(1, ChronoUnit.MINUTES);
            case 2 -> firstAttemptAt.plus(5, ChronoUnit.MINUTES);
            case 3 -> firstAttemptAt.plus(15, ChronoUnit.MINUTES);
            default -> null;
        };

        if (nextAttempt == null || !nextAttempt.isBefore(expiresAt))
        {
            return Optional.empty();
        }

        return Optional.of(nextAttempt);
    }
}