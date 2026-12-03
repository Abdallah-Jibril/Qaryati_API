package ps.qaryati.api.revisor.correctionsuggestion.application;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Reports a visitor correction whose requested decision cannot be recorded. */
@Getter
public class VisitorCorrectionDecisionException extends RuntimeException
{
    private final HttpStatus status;
    private final String errorCode;

    /**
     * Creates the problem mapped to the rejected decision request.
     *
     * @param failure the reason why the decision cannot be recorded
     */
    public VisitorCorrectionDecisionException(Failure failure)
    {
        super(failure.detail);
        status = failure.status;
        errorCode = failure.code;
    }

    /** Client-visible reasons why a correction decision could not be applied. */
    public enum Failure
    {
        NOT_FOUND(HttpStatus.NOT_FOUND, "QRY-COR-001", "No visitor correction exists for the supplied ID."),
        ALREADY_REVIEWED(HttpStatus.CONFLICT, "QRY-COR-002", "The visitor correction has already been reviewed."),
        VILLAGE_UNAVAILABLE(HttpStatus.CONFLICT, "QRY-COR-003", "The correction can only be applied to a published village."),
        CURRENT_VALUE_CHANGED(HttpStatus.CONFLICT, "QRY-COR-004", "The current village value changed. Refresh the correction queue."),
        INVALID_CORRECTION(HttpStatus.CONFLICT, "QRY-COR-005", "The proposed value cannot be applied to the village.");

        private final HttpStatus status;
        private final String code;
        private final String detail;

        /**
         * Associates the failure with its HTTP response.
         *
         * @param status the HTTP status
         * @param code the stable application error code
         * @param detail the client-facing reason
         */
        Failure(HttpStatus status, String code, String detail)
        {
            this.status = status;
            this.code = code;
            this.detail = detail;
        }
    }
}
