package ps.qaryati.api.administration.village.application;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class VillageAdministrativeStatusException extends RuntimeException
{
    private final HttpStatus status;
    private final String errorCode;

    public VillageAdministrativeStatusException(Failure failure)
    {
        super(failure.message);
        status = failure.status;
        errorCode = failure.errorCode;
    }

    public enum Failure
    {
        NOT_FOUND(HttpStatus.NOT_FOUND, "QRY-VIL-001", "No village exists with the provided ID."),
        INVALID_TRANSITION(HttpStatus.CONFLICT, "QRY-VIL-002", "The requested village status transition is not allowed."),
        RESTORE_HISTORY_UNAVAILABLE(HttpStatus.CONFLICT, "QRY-VIL-003", "The status before archiving could not be verified.");

        private final HttpStatus status;
        private final String errorCode;
        private final String message;

        Failure(HttpStatus status, String errorCode, String message)
        {
            this.status = status;
            this.errorCode = errorCode;
            this.message = message;
        }
    }
}
