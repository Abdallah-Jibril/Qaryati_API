package ps.qaryati.api.administration.villagesuggestion.application;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class NewVillageSuggestionReviewException extends RuntimeException
{
    private final HttpStatus status;
    private final String errorCode;

    public NewVillageSuggestionReviewException(Failure failure)
    {
        super(failure.detail);
        status = failure.status;
        errorCode = failure.errorCode;
    }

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

        Failure(HttpStatus status, String errorCode, String detail)
        {
            this.status = status;
            this.errorCode = errorCode;
            this.detail = detail;
        }
    }
}
