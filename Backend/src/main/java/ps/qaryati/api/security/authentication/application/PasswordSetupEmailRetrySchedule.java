package ps.qaryati.api.security.authentication.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/** Calculates when the next mail delivery attempt becomes eligible. */
public final class PasswordSetupEmailRetrySchedule
{
    /** Initializes a password setup email retry schedule. */
    private PasswordSetupEmailRetrySchedule()
    {
    }

    /**
     * Calculates the next eligible delivery time for the failed attempt.
     *
     * @param firstAttemptAt the first attempt at supplied to this operation
     * @param attemptCount the attempt count supplied to this operation
     * @param expiresAt the expires at supplied to this operation
     * @param now the time used for expiry and state checks
     * @return the matching instant if present
     */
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