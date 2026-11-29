package ps.qaryati.api.administration.villagesuggestion.application;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Associates a suggestion review failure with an HTTP status and application error code. */
@Getter
public class NewVillageSuggestionReviewException extends RuntimeException
{
    private final HttpStatus status;
    private final String errorCode;

    /**
     * Creates a new village suggestion review exception with its required collaborators or values.
     *
     * @param failure the failure supplied to this operation
     */
    public NewVillageSuggestionReviewException(Failure failure)
    {
        super(failure.detail);
        status = failure.status;
        errorCode = failure.errorCode;
    }

    /** Allowed failure values for new village suggestion review. */
    public enum Failure
    {
        SUGGESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "QRY-SUG-001", "No new-village suggestion exists with the provided ID."),
        EDITOR_NOT_FOUND(HttpStatus.NOT_FOUND, "QRY-SUG-002", "No staff account exists with the provided editor ID."),
        ALREADY_REVIEWED(HttpStatus.CONFLICT, "QRY-SUG-003", "The suggestion has already been reviewed."),
        EDITOR_UNAVAILABLE(HttpStatus.CONFLICT, "QRY-SUG-004", "The assignee must be an active editor with an unlocked account."),
        DUPLICATE_VILLAGE(HttpStatus.CONFLICT, "QRY-SUG-005", "A village with a matching name already exists in the governorate."),
        VILLAGE_NAME_TOO_LONG(HttpStatus.CONFLICT, "QRY-SUG-006", "Both village names must fit the 50-character limit to create the draft.");

        private final HttpStatus status;
        private final String errorCode;
        private final String detail;

        /**
         * Creates a failure with its required collaborators or values.
         *
         * @param status the status used for validation or filtering
         * @param errorCode the error code supplied to this operation
         * @param detail the detail supplied to this operation
         */
        Failure(HttpStatus status, String errorCode, String detail)
        {
            this.status = status;
            this.errorCode = errorCode;
            this.detail = detail;
        }
    }
}
