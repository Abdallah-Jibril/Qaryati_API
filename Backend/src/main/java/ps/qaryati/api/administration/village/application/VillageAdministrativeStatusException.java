package ps.qaryati.api.administration.village.application;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Associates an administrative village status failure with an HTTP status and error code. */
@Getter
public class VillageAdministrativeStatusException extends RuntimeException
{
    private final HttpStatus status;
    private final String errorCode;

    /**
     * Creates a village administrative status exception with its required collaborators or values.
     *
     * @param failure the failure supplied to this operation
     */
    public VillageAdministrativeStatusException(Failure failure)
    {
        super(failure.message);
        status = failure.status;
        errorCode = failure.errorCode;
    }

    /** Allowed failure values for village administrative status. */
    public enum Failure
    {
        NOT_FOUND(HttpStatus.NOT_FOUND, "QRY-VIL-001", "No village exists with the provided ID."),
        INVALID_TRANSITION(HttpStatus.CONFLICT, "QRY-VIL-002", "The requested village status transition is not allowed."),
        RESTORE_HISTORY_UNAVAILABLE(HttpStatus.CONFLICT, "QRY-VIL-003", "The status before archiving could not be verified.");

        private final HttpStatus status;
        private final String errorCode;
        private final String message;

        /**
         * Creates a failure with its required collaborators or values.
         *
         * @param status the status used for validation or filtering
         * @param errorCode the error code supplied to this operation
         * @param message the message supplied to this operation
         */
        Failure(HttpStatus status, String errorCode, String message)
        {
            this.status = status;
            this.errorCode = errorCode;
            this.message = message;
        }
    }
}
